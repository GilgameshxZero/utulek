package com.gilgamesh.maildirt

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebSettings
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.ByteArrayInputStream
import kotlin.math.abs
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun MaildirtApp(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val granted = rememberStorageGranted()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { result -> granted.value = result }
    val contactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(granted.value) {
        if (!granted.value) return@LaunchedEffect
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(OpenRequests.pending) {
        OpenRequests.pending?.let { request ->
            vm.openFromNotification(request.folderId, request.folderRole, request.path)
            OpenRequests.pending = null
        }
    }

    val appLifecycle = LocalLifecycleOwner.current
    DisposableEffect(appLifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.onAppResume()
        }
        appLifecycle.lifecycle.addObserver(observer)
        onDispose { appLifecycle.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(vm.toast) {
        val message = vm.toast
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            vm.consumeToast()
        }
    }

    if (!granted.value) {
        PermissionScreen(
            needsRuntimePermission = StorageAccess.needsRuntimePermission(),
            onGrant = {
                if (StorageAccess.needsRuntimePermission()) {
                    permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    StorageAccess.openSystemSettings(context)
                }
            },
        )
        return
    }

    val screen = vm.screen
    BackHandler(enabled = screen !is Screen.Messages) { vm.back() }

    when (screen) {
        Screen.Settings -> SettingsScreen(vm)
        is Screen.Messages -> MessageListScreen(vm, screen.folderId)
        is Screen.Message -> MessageScreen(vm, screen.folderId)
        is Screen.CalendarReply -> CalendarReplyScreen(vm)
        is Screen.FolderEditor -> FolderEditorScreen(vm, screen)
        is Screen.IdentityEditor -> IdentityEditorScreen(vm, screen)
        Screen.Compose -> ComposeScreen(vm)
        Screen.PickIdentity -> IdentityPickerScreen(vm)
        is Screen.PickMaildir -> PickMaildirScreen(vm, screen)
        is Screen.GoToItem -> GoToItemScreen(vm, screen)
    }
}

@Composable
internal fun rememberStorageGranted(): MutableState<Boolean> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(StorageAccess.hasAccess(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                state.value = StorageAccess.hasAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return state
}

@Composable
private fun PermissionScreen(needsRuntimePermission: Boolean, onGrant: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(ScreenPadding),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Storage access needed", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        Text(
            if (needsRuntimePermission) {
                "maildirt reads maildirs from shared storage. Grant storage access to continue."
            } else {
                "maildirt reads maildirs from shared storage. Allow \"All files access\" for maildirt in the system settings, then come back."
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(20.dp))
        Button(shape = RectangleShape, onClick = onGrant) { Text("Grant access") }
    }
}

@Composable
internal fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    leading: (@Composable RowScope.() -> Unit)? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = 4.dp,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(Color.Black)
            .padding(horizontal = horizontalPadding / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(width = 44.dp, height = 52.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else if (leading == null) {
            Spacer(Modifier.width(8.dp))
        }
        leading?.invoke(this)
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(enabled = onTitleClick != null) { onTitleClick?.invoke() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (onTitleClick != null) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_down),
                    contentDescription = "Switch",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        actions()
    }
}

@Composable
internal fun BarIcon(
    icon: Int,
    description: String,
    enabled: Boolean = true,
    tint: Color = Color.Black,
    size: Dp = 52.dp,
    onClick: () -> Unit,
) {
    // Top-bar actions are narrower than their height so three of them do not
    // eat half the bar; content callers still get square boxes.
    val boxWidth = if (size == 52.dp) 44.dp else size
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(width = boxWidth, height = size),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = if (enabled) tint else (if (tint == Color.White) Color(0x99FFFFFF) else Color(0x66000000)),
            modifier = Modifier.size(22.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageListScreen(vm: MainViewModel, folderId: String) {
    val folder = vm.folder(folderId)
    val messages = vm.messages
    val loading = vm.listLoading
    val error = vm.listError
    val selection = vm.selection
    val selectionMode = selection.isNotEmpty()
    val ownAddresses = remember(vm.config.identities) {
        vm.config.identities
            .map { it.email.trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
    }
    var selectionMenu by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    var folderMenu by remember { mutableStateOf(false) }
    val folders = vm.folders()
    val searchActive = vm.searchActive
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(searchActive, vm.searchFocusRequested) {
        if (searchActive && vm.searchFocusRequested) {
            searchFocusRequester.requestFocus()
            vm.consumeSearchFocus()
        }
    }

    Scaffold(
        topBar = {
            if (selectionMode) {
                AppTopBar(
                    title = "${selection.size} selected",
                    onBack = { vm.clearSelection() },
                    actions = {
                        if (folder?.hasRole(FolderRole.POSTPONED) == true) {
                            // Drafts are edited individually; no archive/delete from the list.
                        } else if (folder?.hasRole(FolderRole.ARCHIVE) == true) {
                            IconButton(
                                modifier = Modifier.size(width = 44.dp, height = 52.dp),
                                onClick = { vm.deleteSelected() },
                                enabled = !vm.actionInProgress,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_delete),
                                    contentDescription = "Delete selected",
                                    modifier = Modifier.size(22.dp),
                                    tint = Color.White,
                                )
                            }
                        } else {
                            IconButton(
                                modifier = Modifier.size(width = 44.dp, height = 52.dp),
                                onClick = { vm.archiveSelected() },
                                enabled = !vm.actionInProgress,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_archive),
                                    contentDescription = "Archive selected",
                                    modifier = Modifier.size(22.dp),
                                    tint = Color.White,
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { selectionMenu = true }, modifier = Modifier.size(width = 44.dp, height = 52.dp)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_more_vert),
                                    contentDescription = "Selection actions",
                                    modifier = Modifier.size(22.dp),
                                    tint = Color.White,
                                )
                            }
                            DropdownMenu(shape = RectangleShape, border = BorderStroke(1.dp, Color.Black), containerColor = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp, 
                                expanded = selectionMenu,
                                onDismissRequest = { selectionMenu = false },
                            ) {
                                CompactMenuItem(
                                    text = { Text("Mark read") },
                                    enabled = !vm.actionInProgress,
                                    onClick = {
                                        selectionMenu = false
                                        vm.markSelected(true)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Mark unread") },
                                    enabled = !vm.actionInProgress,
                                    onClick = {
                                        selectionMenu = false
                                        vm.markSelected(false)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Move to maildir...") },
                                    enabled = folder?.hasRole(FolderRole.POSTPONED) != true &&
                                        vm.folders().any { it.id != folderId } &&
                                        !vm.actionInProgress,
                                    onClick = {
                                        selectionMenu = false
                                        vm.openMovePicker(true)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Select all") },
                                    enabled = !vm.actionInProgress,
                                    onClick = {
                                        selectionMenu = false
                                        vm.selectAll()
                                    },
                                )
                            }
                        }
                    },
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(Color.Black)
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (searchActive) {
                        BarIcon(R.drawable.ic_back, "Close search", tint = Color.White) {
                            vm.clearSearch()
                        }
                        BasicTextField(
                            value = vm.searchQuery,
                            onValueChange = { vm.updateSearchQuery(it) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(Color.White),
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxWidth()) {
                                    if (vm.searchQuery.isEmpty()) {
                                        Text(
                                            "Search",
                                            fontSize = 16.sp,
                                            fontStyle = FontStyle.Italic,
                                            color = Color.White,
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(searchFocusRequester),
                        )
                        BarIcon(
                            if (vm.searchBody) R.drawable.ic_search_all else R.drawable.ic_search_headers,
                            if (vm.searchBody) "Searching headers and body" else "Searching headers only",
                            tint = Color.White,
                        ) { vm.toggleSearchScope() }
                        BarIcon(
                            R.drawable.ic_arrow_up,
                            "Previous match",
                            enabled = !vm.searchLoading,
                            tint = Color.White,
                        ) { vm.previousSearchMatch() }
                        BarIcon(
                            R.drawable.ic_arrow_down,
                            "Next match",
                            enabled = !vm.searchLoading,
                            tint = Color.White,
                        ) { vm.nextSearchMatch() }
                    } else {
                        Box {
                            AppTopBar(
                                title = folder?.displayName ?: "maildirt",
                                horizontalPadding = 0.dp,
                                onTitleClick = if (folders.size > 1) {
                                    { folderMenu = true }
                                } else {
                                    null
                                },
                                actions = {
                                    BarIcon(R.drawable.ic_search, "Search", tint = Color.White) {
                                        vm.beginSearch()
                                    }
                                    BarIcon(R.drawable.ic_send, "New message", tint = Color.White) {
                                        vm.openComposeNew()
                                    }
                                    Box {
                                        BarIcon(
                                            R.drawable.ic_more_vert,
                                            "More actions",
                                            tint = Color.White,
                                        ) { listMenu = true }
                                        DropdownMenu(shape = RectangleShape, border = BorderStroke(1.dp, Color.Black), containerColor = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp, 
                                            expanded = listMenu,
                                            onDismissRequest = { listMenu = false },
                                        ) {
                                            CompactMenuItem(
                                                text = { Text("Go to") },
                                                onClick = {
                                                    listMenu = false
                                                    vm.openGoToItem()
                                                },
                                            )
                                            CompactMenuItem(
                                                text = { Text("Refresh") },
                                                onClick = {
                                                    listMenu = false
                                                    vm.refreshAll()
                                                },
                                            )
                                            CompactMenuItem(
                                                text = { Text("Settings") },
                                                onClick = {
                                                    listMenu = false
                                                    vm.openSettings()
                                                },
                                            )
                                        }
                                    }
                                },
                            )
                            DropdownMenu(shape = RectangleShape, border = BorderStroke(1.dp, Color.Black), containerColor = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp, 
                                expanded = folderMenu,
                                onDismissRequest = { folderMenu = false },
                            ) {
                                for (candidate in folders) {
                                    CompactMenuItem(
                                        text = {
                                            Text(
                                                candidate.displayName,
                                                fontSize = 16.sp,
                                                fontWeight = if (candidate.id == folderId) {
                                                    FontWeight.SemiBold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                            )
                                        },
                                        trailingIcon = if (candidate.id == folderId) {
                                            {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_check),
                                                    contentDescription = "Current maildir",
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            folderMenu = false
                                            vm.openFolder(candidate.id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                folder == null -> Column(Modifier.fillMaxSize().padding(ScreenPadding)) {
                    Text("No maildirs configured.", fontSize = 13.sp, fontStyle = FontStyle.Italic)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Open settings",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { vm.openSettings() }
                            .padding(vertical = 8.dp),
                    )
                }
                loading && messages.isEmpty() -> Text(
                    "Loading...",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp),
                )
                error != null -> Text(
                    "Could not read this folder:\n$error",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp),
                )
                messages.isEmpty() -> Text(
                    "No messages.",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp),
                )
                else -> {
                    val paged = vm.config.pagedScrolling
                    val base = Modifier.fillMaxSize()
                    LazyColumn(
                        state = vm.listState,
                        userScrollEnabled = !paged,
                        modifier = if (paged) base.pagedScroll(vm.listState) else base,
                    ) {
                        items(messages, key = { it.relativePath }) { entry ->
                            MessageRow(
                                entry = entry,
                                ownAddresses = ownAddresses,
                                selected = entry.relativePath in selection,
                                selectionMode = selectionMode,
                                searchMatch = entry.relativePath == vm.currentSearchMatch,
                                onClick = {
                                    if (selectionMode) {
                                        vm.toggleSelection(entry.relativePath)
                                    } else {
                                        vm.openMessage(entry.relativePath)
                                    }
                                },
                                onLongClick = { vm.startSelection(entry.relativePath) },
                            )
                        }
                    }
                }
            }
        }
    }

}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    entry: MaildirEntry,
    ownAddresses: Set<String>,
    selected: Boolean,
    selectionMode: Boolean,
    searchMatch: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val fromSelf = remember(entry.fromAddress, ownAddresses) {
        ownAddresses.isNotEmpty() &&
            MailText.addressesOf(entry.fromAddress).any { it in ownAddresses }
    }
    val senderLabel = remember(entry.from, entry.to, fromSelf) {
        if (fromSelf) {
            MailText.firstAddressLabel(entry.to) ?: entry.from
        } else {
            entry.from
        }
    }
    ItemRow(
        onClick = onClick,
        onLongClick = onLongClick,
        leading = if ((selectionMode && selected) || searchMatch) {
            {
                if (selectionMode && selected) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = "Selected",
                        modifier = Modifier.padding(end = 5.dp).size(18.dp),
                    )
                } else {
                    Text(
                        "\u25B6",
                        fontSize = 10.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(end = 5.dp),
                    )
                }
            }
        } else {
            null
        },
        title = {
            if (entry.unread) {
                Text("\u25CF", fontSize = 7.sp, modifier = Modifier.padding(end = 4.dp))
            }
            if (fromSelf) {
                Icon(
                    painter = painterResource(R.drawable.ic_send),
                    contentDescription = "From your address",
                    modifier = Modifier.padding(end = 4.dp).size(13.dp),
                )
            }
            Text(
                senderLabel,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (entry.hasAttachments || entry.replied) {
                Row(
                    modifier = Modifier.padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (entry.hasAttachments) {
                        Icon(
                            painter = painterResource(R.drawable.ic_attachment),
                            contentDescription = "Attachment",
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    if (entry.replied) {
                        Icon(
                            painter = painterResource(R.drawable.ic_reply),
                            contentDescription = "Replied",
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                formatListDate(entry.date),
                fontSize = 11.sp,
                lineHeight = 20.sp,
                fontStyle = FontStyle.Italic,
            )
        },
        subtitle = {
            Text(
                entry.subject,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageScreen(vm: MainViewModel, folderId: String) {
    val context = LocalContext.current
    val folder = vm.folder(folderId)
    val entry = vm.currentEntry
    val parsed = vm.parsed
    val loading = vm.messageLoading
    val error = vm.messageError
    val currentMime = vm.viewAlternative ?: parsed?.let {
        defaultMime(it, vm.config.defaultMime == MimePreference.HTML)
    }
    val showSource = vm.showSource
    val html = remember(parsed, currentMime, showSource, vm.rawSource) {
        vm.renderHtml(parsed, currentMime, showSource, vm.rawSource)
    }
    var menuExpanded by remember { mutableStateOf(false) }
    val pagedScrolling = vm.config.pagedScrolling

    Scaffold(
        topBar = {
            AppTopBar(
                    title = if (showSource) "Source" else parsed?.subject ?: "Message",
                    onBack = { vm.back() },
                    actions = {
                        if (folder?.hasRole(FolderRole.POSTPONED) == true) {
                            IconButton(
                                onClick = {
                                    val path = entry?.relativePath ?: return@IconButton
                                    vm.openDraft(folderId, path)
                                },
                                modifier = Modifier.size(width = 44.dp, height = 52.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_edit),
                                    contentDescription = "Edit draft",
                                    modifier = Modifier.size(22.dp),
                                    tint = Color.White,
                                )
                            }
                        } else {
                            if (folder?.hasRole(FolderRole.ARCHIVE) == true) {
                                IconButton(
                                    onClick = { vm.deleteCurrent() },
                                    enabled = !vm.actionInProgress,
                                    modifier = Modifier.size(width = 44.dp, height = 52.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = "Delete",
                                        modifier = Modifier.size(22.dp),
                                        tint = Color.White,
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = { vm.archiveCurrent() },
                                    enabled = !vm.actionInProgress,
                                    modifier = Modifier.size(width = 44.dp, height = 52.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_archive),
                                        contentDescription = "Archive",
                                        modifier = Modifier.size(22.dp),
                                        tint = Color.White,
                                    )
                                }
                            }
                            val replyAll = vm.config.defaultReplyAll
                            IconButton(
                                onClick = { vm.replyCurrent(replyAll) },
                                enabled = parsed != null,
                                modifier = Modifier.size(width = 44.dp, height = 52.dp),
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (replyAll) R.drawable.ic_reply_all else R.drawable.ic_reply,
                                    ),
                                    contentDescription = if (replyAll) "Reply all" else "Reply",
                                    modifier = Modifier.size(22.dp),
                                    tint = Color.White,
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(width = 44.dp, height = 52.dp)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_more_vert),
                                    contentDescription = "More actions",
                                    modifier = Modifier.size(22.dp),
                                    tint = Color.White,
                                )
                            }
                            DropdownMenu(shape = RectangleShape, border = BorderStroke(1.dp, Color.Black), containerColor = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp,
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                if (!showSource && parsed?.calendar?.canRespond == true) {
                                    CompactMenuItem(
                                        text = { Text("Respond to invite") },
                                        enabled = !vm.calendarReplySending,
                                        onClick = {
                                            menuExpanded = false
                                            vm.openCalendarReply()
                                        },
                                    )
                                }
                                CompactMenuItem(
                                    text = { Text("Reply") },
                                    enabled = parsed != null,
                                    onClick = {
                                        menuExpanded = false
                                        vm.replyCurrent(false)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Reply all") },
                                    enabled = parsed != null,
                                    onClick = {
                                        menuExpanded = false
                                        vm.replyCurrent(true)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Forward") },
                                    enabled = parsed != null,
                                    onClick = {
                                        menuExpanded = false
                                        vm.forwardCurrent()
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Mark as unread") },
                                    enabled = entry?.unread == false && !vm.actionInProgress,
                                    onClick = {
                                        menuExpanded = false
                                        vm.markCurrentUnread()
                                    },
                                )
                                CompactMenuItem(
                                    text = {
                                        Text(if (showSource) "View formatted message" else "View source")
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        vm.toggleSource()
                                    },
                                )
                                if (!showSource) {
                                    for (alternative in parsed?.alternatives.orEmpty()) {
                                        if (alternative.mimeType.equals(currentMime, ignoreCase = true)) {
                                            continue
                                        }
                                        if (alternative.content.isBlank()) continue
                                        CompactMenuItem(
                                            text = { Text("View as ${alternative.mimeType}") },
                                            onClick = {
                                                menuExpanded = false
                                                vm.chooseAlternative(alternative.mimeType)
                                            },
                                        )
                                    }
                                }
                                CompactMenuItem(
                                    text = { Text("Move to maildir...") },
                                    enabled = vm.folders().any { it.id != folderId } &&
                                        !vm.actionInProgress,
                                    onClick = {
                                        menuExpanded = false
                                        vm.openMovePicker(false)
                                    },
                                )
                            }
                        }
                    },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                loading -> Text(
                    "Loading message...",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp),
                )
                error != null -> Text(
                    "Could not open message:\n$error",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp),
                )
                html != null -> MessageWebView(
                    html = html,
                    attachments = parsed?.attachments.orEmpty(),
                    remoteImages = vm.remoteImages,
                    context = context,
                    pagedScrolling = pagedScrolling,
                    loadImage = { url -> vm.loadRemoteImage(url) },
                )
                else -> Text(
                    "Nothing to show.",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp),
                )
            }
        }
    }

}

@Composable
private fun MessageWebView(
    html: String,
    attachments: List<Attachment>,
    remoteImages: Boolean,
    context: Context,
    pagedScrolling: Boolean,
    loadImage: (String) -> Pair<ByteArray, String>?,
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            ScrollAwareWebView(ctx).apply {
                setBackgroundColor(AndroidColor.WHITE)
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                settings.loadsImagesAutomatically = true
                // Keep remote images across opens; the e-ink device goes offline often.
                settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                settings.useWideViewPort = false
                settings.loadWithOverviewMode = false
                settings.blockNetworkLoads = !remoteImages
                overScrollMode = View.OVER_SCROLL_NEVER
                this.paged = pagedScrolling
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val url = request?.url?.toString() ?: return false
                        return handleMessageUrl(url, context, attachments)
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val url = request?.url?.toString() ?: return null
                        if (!remoteImages || !url.startsWith("http", ignoreCase = true)) return null
                        val accept = request.requestHeaders["Accept"].orEmpty()
                        if (!accept.contains("image", ignoreCase = true)) return null
                        val image = loadImage(url) ?: return null
                        return WebResourceResponse(
                            image.second,
                            null,
                            ByteArrayInputStream(image.first),
                        )
                    }
                }
                tag = html.hashCode() to remoteImages
                loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            }
        },
        update = { webView ->
            webView.settings.blockNetworkLoads = !remoteImages
            (webView as? ScrollAwareWebView)?.paged = pagedScrolling
            val key = html.hashCode() to remoteImages
            if (webView.tag != key) {
                webView.tag = key
                webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            }
        },
    )
}

private class ScrollAwareWebView(context: Context) : WebView(context) {
    var paged = true

    private var touchStartX = 0f
    private var touchStartY = 0f
    private var swiped = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!paged) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchStartX = event.x
                touchStartY = event.y
                swiped = false
                return super.onTouchEvent(event)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - touchStartX
                val dy = event.y - touchStartY
                if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                    if (!swiped) {
                        swiped = true
                        val cancel = MotionEvent.obtain(event)
                        cancel.action = MotionEvent.ACTION_CANCEL
                        super.onTouchEvent(cancel)
                        cancel.recycle()
                    }
                    return true
                }
                return super.onTouchEvent(event)
            }
            MotionEvent.ACTION_UP -> {
                if (swiped) {
                    val dy = event.y - touchStartY
                    if (abs(dy) > 40f) {
                        scrollByPage(if (dy < 0) 1 else -1)
                    }
                    return true
                }
                return super.onTouchEvent(event)
            }
            MotionEvent.ACTION_CANCEL -> {
                swiped = false
                return super.onTouchEvent(event)
            }
        }
        return super.onTouchEvent(event)
    }

    private fun scrollByPage(direction: Int) {
        val page = (height * PAGE_FRACTION).toInt().coerceAtLeast(1)
        val max = (computeVerticalScrollRange() - height).coerceAtLeast(0)
        scrollTo(0, (scrollY + direction * page).coerceIn(0, max))
    }

    private companion object {
        const val PAGE_FRACTION = 0.9f
    }
}

/**
 * One page down/up, snapped to the item boundary at or before the page
 * position so a swipe never lands mid-row. Absolute targets keep swipes at the
 * top/bottom from accumulating a scroll backlog.
 */
private fun pageTarget(state: LazyListState, down: Boolean): Pair<Int, Int>? {
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty() || info.totalItemsCount == 0) return null
    val viewport = info.viewportSize.height
    if (viewport <= 0) return null
    val first = visible.first()
    val last = visible.last()

    if (down) {
        if (!state.canScrollForward) return null
        val target = viewport.toFloat() - first.offset
        val lastBottom = last.offset - first.offset + last.size
        if (target >= lastBottom) {
            // The page ends beyond the laid-out rows; step to the next item.
            val average = visible.sumOf { it.size }.toFloat() / visible.size
            val extra = ((target - lastBottom) / average).toInt()
            val index = (last.index + 1 + extra).coerceAtMost(info.totalItemsCount - 1)
            return index to 0
        }
        // Round the page distance down to the previous whole row.
        val anchor = visible.lastOrNull { it.offset - first.offset <= target } ?: first
        return anchor.index to 0
    }

    if (!state.canScrollBackward) return null
    val average = visible.sumOf { it.size }.toFloat() / visible.size
    val items = (viewport / average).toInt().coerceAtLeast(1)
    return (first.index - items).coerceAtLeast(0) to 0
}

@Composable
internal fun Modifier.pagedScroll(state: LazyListState): Modifier {
    val scope = rememberCoroutineScope()
    return this.pointerInput(state) {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                if (abs(total) > 40f) {
                    pageTarget(state, down = total < 0)?.let { (index, offset) ->
                        scope.launch { state.scrollToItem(index, offset) }
                    }
                }
                total = 0f
            },
            onDragCancel = { total = 0f },
            onVerticalDrag = { change, dragAmount ->
                change.consume()
                total += dragAmount
            },
        )
    }
}

@Composable
internal fun Modifier.pagedScroll(state: ScrollState): Modifier {
    val scope = rememberCoroutineScope()
    return this.pointerInput(state) {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                if (abs(total) > 40f) {
                    val page = (state.viewportSize * 0.9f).toInt().coerceAtLeast(1)
                    val direction = if (total < 0) 1 else -1
                    val target = (state.value + direction * page).coerceIn(0, state.maxValue)
                    scope.launch { state.scrollTo(target) }
                }
                total = 0f
            },
            onDragCancel = { total = 0f },
            onVerticalDrag = { change, dragAmount ->
                change.consume()
                total += dragAmount
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoToItemScreen(vm: MainViewModel, target: Screen.GoToItem) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val total = vm.messages.size
    val current = if (total == 0) 0 else {
        (vm.listState.firstVisibleItemIndex + 1).coerceIn(1, total)
    }
    val placeholder = if (total == 0) "No messages" else "1 to $total, currently $current"
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Go to",
                onBack = { vm.back() },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            FormField(
                value = text,
                onValueChange = { value -> text = value.filter { it.isDigit() } },
                placeholder = placeholder,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.focusRequester(focusRequester),
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(16.dp))
            Button(shape = RectangleShape,
                onClick = {
                    val number = text.toIntOrNull()
                    if (number == null) {
                        error = "Enter a number"
                    } else {
                        val result = vm.goToItem(target.folderId, number)
                        if (result != null) error = result
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Go")
            }
        }
    }
}

private fun defaultMime(message: ParsedMessage, preferHtml: Boolean): String? = when {
    preferHtml && !message.html.isNullOrBlank() -> "text/html"
    !message.text.isNullOrBlank() -> "text/plain"
    !message.html.isNullOrBlank() -> "text/html"
    else -> message.alternatives.firstOrNull()?.mimeType
}

private fun handleMessageUrl(
    url: String,
    context: Context,
    attachments: List<Attachment>,
): Boolean {
    if (url.startsWith("maildirt://attachment/")) {
        val index = url.removePrefix("maildirt://attachment/").substringBefore('/').toIntOrNull()
        if (index != null) openAttachment(context, attachments.getOrNull(index), share = false)
        return true
    }
    if (url.startsWith("maildirt://share/")) {
        val index = url.removePrefix("maildirt://share/").substringBefore('/').toIntOrNull()
        if (index != null) openAttachment(context, attachments.getOrNull(index), share = true)
        return true
    }
    if (url.startsWith("http://", true) ||
        url.startsWith("https://", true) ||
        url.startsWith("mailto:", true)
    ) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        return true
    }
    return false
}

private fun openAttachment(context: Context, attachment: Attachment?, share: Boolean) {
    if (attachment == null) return
    val uri = runCatching {
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            attachment.file,
        )
    }.getOrNull() ?: return

    val intent = if (share) {
        Intent(Intent.ACTION_SEND).apply {
            type = attachment.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    runCatching {
        context.startActivity(
            if (share) Intent.createChooser(intent, "Share attachment") else intent,
        )
    }.onFailure {
        Toast.makeText(context, "No app can open this attachment", Toast.LENGTH_SHORT).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickMaildirScreen(vm: MainViewModel, picker: Screen.PickMaildir) {
    val folders = vm.folders().filter { it.id != picker.folderId }
    Scaffold(
        topBar = {
            AppTopBar(
                title = "Move to maildir",
                onBack = { vm.back() },
            )
        },
    ) { padding ->
        if (folders.isEmpty()) {
            Text(
                "No other maildirs configured.",
                fontSize = 13.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(padding).padding(ScreenPadding),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(folders, key = { it.id }) { folder ->
                    ListRow(
                        title = folder.displayName,
                        subtitle = folder.path,
                        onClick = {
                            if (picker.forSelection) {
                                vm.moveSelected(picker.folderId, folder.id)
                            } else {
                                vm.moveCurrent(picker.folderId, folder.id)
                            }
                        },
                    )
                }
            }
        }
    }
}




private fun formatListDate(timestamp: Long): String {
    val minutes = (System.currentTimeMillis() - timestamp) / 60_000L
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        minutes < 60 * 24 -> "${minutes / 60}h"
        minutes < 60 * 24 * 7 -> "${minutes / (60 * 24)}d"
        else -> formatDateTime(timestamp)
    }
}
