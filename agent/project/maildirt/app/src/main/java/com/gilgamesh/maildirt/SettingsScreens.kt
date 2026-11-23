package com.gilgamesh.maildirt

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val granted = rememberStorageGranted()
    val folders = vm.folders()
    val scrollState = vm.settingsScrollState
    val paged = vm.config.pagedScrolling
    var cacheText by remember { mutableStateOf(vm.config.imageCacheMb.toString()) }
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) {
        cacheBytes = withContext(Dispatchers.IO) { vm.imageCacheBytes() }
    }
    DisposableEffect(Unit) {
        onDispose { cacheText.toIntOrNull()?.let { vm.setImageCacheMb(it) } }
    }
    var pollText by remember { mutableStateOf(vm.config.notifyPollSeconds.toString()) }

    DisposableEffect(Unit) {
        onDispose {
            pollText.toIntOrNull()?.let { vm.setNotifyPollSeconds(it) }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Settings",
                onBack = { vm.back() },
            )
        },
    ) { padding ->
        val base = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(scrollState, enabled = !paged)
        val columnModifier = if (paged) base.pagedScroll(scrollState) else base
        Column(modifier = columnModifier) {
            SectionHeader("Storage")
            ValueRow(
                title = "Storage access",
                value = if (granted.value) "Granted" else "Not granted",
                onClick = if (granted.value) null else {
                    { StorageAccess.openSystemSettings(context) }
                },
            )
            if (!granted.value) {
                Text(
                    "maildirt needs access to shared storage to read maildirs.",
                    fontSize = 11.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 4.dp),
                )
            }

            SectionHeader("Appearance")
            ValueRow(
                title = "Scrolling",
                value = if (paged) "Paged" else "Smooth",
                onClick = { vm.setPagedScrolling(!paged) },
            )
            ValueRow(
                title = "Reply action",
                value = if (vm.config.defaultReplyAll) "Reply all" else "Reply",
                onClick = { vm.setDefaultReplyAll(!vm.config.defaultReplyAll) },
            )
            ValueRow(
                title = "Message format",
                value = if (vm.config.defaultMime == MimePreference.PLAIN) "Plain" else "HTML",
                onClick = {
                    vm.setDefaultMime(
                        if (vm.config.defaultMime == MimePreference.PLAIN) {
                            MimePreference.HTML
                        } else {
                            MimePreference.PLAIN
                        },
                    )
                },
            )
            ValueRow(
                title = "Remote images",
                value = if (vm.config.loadRemoteImages) "Load" else "Block",
                onClick = { vm.updateRemoteImages(!vm.config.loadRemoteImages) },
            )

            SectionHeader("Notifications")
            ValueRow(
                title = "Sound",
                value = if (vm.config.notifySound) "Sound" else "Silent",
                onClick = { vm.setNotifySound(!vm.config.notifySound) },
            )
            ValueRow(
                title = "Lock screen content",
                value = if (vm.config.notifyShowContent) "Show" else "Hide",
                onClick = { vm.setNotifyShowContent(!vm.config.notifyShowContent) },
            )
            Column(Modifier.padding(horizontal = ScreenPadding)) {
                FormField(
                    value = pollText,
                    onValueChange = { value -> pollText = value.filter { it.isDigit() } },
                    label = "Check interval (seconds)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            ValueRow(
                title = "Watcher",
                value = when {
                    !WatcherStatus.active -> "Inactive"
                    WatcherStatus.folderCount == 0 -> "No maildir"
                    else -> "Active"
                },
            )

            SectionHeader("Cache")
            Column(Modifier.padding(horizontal = ScreenPadding)) {
                FormField(
                    value = cacheText,
                    onValueChange = { value -> cacheText = value.filter { it.isDigit() } },
                    label = "Maximum image cache (MB)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .border(1.dp, Color.Black)
                        .clickable {
                            vm.clearImageCache()
                            cacheBytes = 0L
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("Clear image cache", fontSize = 16.sp)
                }
                Text(
                    text = cacheBytes?.let { formatSize(it) } ?: "\u2026",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                )
            }

            SectionHeader("Maildirs", addLabel = "Add maildir", onAdd = { vm.openFolderEditor(null) })
            if (folders.isEmpty()) {
                Text(
                    "No maildirs configured.",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 6.dp),
                )
            }
            for ((folderIndex, folder) in folders.withIndex()) {
                var menuOpen by remember(folder.id) { mutableStateOf(false) }
                ItemRow(
                    onClick = { vm.openFolderEditor(folder.id) },
                    title = {
                        Text(
                            folder.displayName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    },
                    subtitle = {
                        Text(
                            if (folder.notifyOnNew) "${folder.path} · notify on new" else folder.path,
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailing = {
                        Box {
                            BarIcon(R.drawable.ic_more_vert, "Maildir actions", size = 36.dp) { menuOpen = true }
                            DropdownMenu(shape = RectangleShape, border = BorderStroke(1.dp, Color.Black), containerColor = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp,
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                CompactMenuItem(
                                    text = { Text("Move up", fontSize = 16.sp) },
                                    enabled = folderIndex > 0,
                                    onClick = {
                                        menuOpen = false
                                        vm.moveFolder(folder.id, -1)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Move down", fontSize = 16.sp) },
                                    enabled = folderIndex < folders.lastIndex,
                                    onClick = {
                                        menuOpen = false
                                        vm.moveFolder(folder.id, 1)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Remove", fontSize = 16.sp) },
                                    onClick = {
                                        menuOpen = false
                                        vm.removeFolder(folder.id)
                                    },
                                )
                            }
                        }
                    },
                )
            }

            SectionHeader("Roles")
            for (role in listOf(
                FolderRole.ARCHIVE,
                FolderRole.SENT,
                FolderRole.POSTPONED,
            )) {
                var roleMenu by remember(role) { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { roleMenu = true }
                        .padding(horizontal = ScreenPadding, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(roleLabel(role), fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Box {
                        Text(
                            vm.folderForRole(role)?.displayName ?: "None",
                            fontSize = 13.sp,
                            fontStyle = FontStyle.Italic,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                        DropdownMenu(shape = RectangleShape, border = BorderStroke(1.dp, Color.Black), containerColor = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp, 
                            expanded = roleMenu,
                            onDismissRequest = { roleMenu = false },
                        ) {
                        CompactMenuItem(
                            text = { Text("None", fontSize = 16.sp) },
                            onClick = {
                                roleMenu = false
                                vm.setRole(role, null)
                            },
                        )
                        for (candidate in folders) {
                            val current = candidate.id == vm.folderForRole(role)?.id
                            CompactMenuItem(
                                text = {
                                    Text(
                                        candidate.displayName,
                                        fontSize = 16.sp,
                                        fontWeight = if (current) {
                                            FontWeight.SemiBold
                                        } else {
                                            FontWeight.Normal
                                        },
                                    )
                                },
                                trailingIcon = if (current) {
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
                                    roleMenu = false
                                    vm.setRole(role, candidate.id)
                                },
                            )
                        }
                    }
                }
            }
            }

            SectionHeader("Sender identities", addLabel = "Add identity", onAdd = { vm.openIdentityEditor(null) })
            if (vm.identities().isEmpty()) {
                Text(
                    "No sender identities configured.",
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 6.dp),
                )
            }
            val identityList = vm.identities()
            for ((identityIndex, identity) in identityList.withIndex()) {
                var menuOpen by remember(identity.id) { mutableStateOf(false) }
                ItemRow(
                    onClick = { vm.openIdentityEditor(identity.id) },
                    title = {
                        Text(
                            identity.displayLabel,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    },
                    subtitle = {
                        Text(
                            if (identity.authMode == AuthMode.XOAUTH2) {
                                "XOAUTH2 \u00b7 ${identity.smtpHost}"
                            } else {
                                "SMTP \u00b7 ${identity.smtpHost}"
                            },
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailing = {
                        Box {
                            BarIcon(R.drawable.ic_more_vert, "Identity actions", size = 36.dp) { menuOpen = true }
                            DropdownMenu(shape = RectangleShape, border = BorderStroke(1.dp, Color.Black), containerColor = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp,
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                CompactMenuItem(
                                    text = { Text("Move up", fontSize = 16.sp) },
                                    enabled = identityIndex > 0,
                                    onClick = {
                                        menuOpen = false
                                        vm.moveIdentity(identity.id, -1)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Move down", fontSize = 16.sp) },
                                    enabled = identityIndex < identityList.lastIndex,
                                    onClick = {
                                        menuOpen = false
                                        vm.moveIdentity(identity.id, 1)
                                    },
                                )
                                CompactMenuItem(
                                    text = { Text("Remove", fontSize = 16.sp) },
                                    onClick = {
                                        menuOpen = false
                                        vm.removeIdentity(identity.id)
                                    },
                                )
                            }
                        }
                    },
                )
            }

            Text(
                "maildirt 0.7.5",
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 16.dp),
            )
        }
    }
}

@Composable
internal fun FolderEditorScreen(vm: MainViewModel, editor: Screen.FolderEditor) {
    val initial = editor.folderId?.let { vm.folder(it) }
    var path by remember(editor.folderId) { mutableStateOf(initial?.path.orEmpty()) }
    var notifyOnNew by remember(editor.folderId) { mutableStateOf(initial?.notifyOnNew ?: false) }
    var error by remember(editor.folderId) { mutableStateOf<String?>(null) }
    val paged = vm.config.pagedScrolling
    val scrollState = rememberScrollState()

    fun save(): Boolean {
        if (editor.folderId == null && path.isBlank()) return true
        val result = if (editor.folderId == null) {
            vm.addFolder(path, notifyOnNew)
        } else {
            vm.updateFolder(editor.folderId, path, notifyOnNew)
        }
        return if (result == null) {
            true
        } else {
            error = result
            false
        }
    }

    BackHandler { if (save()) vm.back() }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (editor.folderId == null) "Add maildir" else "Edit maildir",
                onBack = { if (save()) vm.back() },
            )
        },
    ) { padding ->
        val base = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(scrollState, enabled = !paged)
            .padding(horizontal = ScreenPadding, vertical = 8.dp)
        val modifier = if (paged) base.pagedScroll(scrollState) else base
        Column(modifier = modifier) {
            FormField(
                label = "Path",
                value = path,
                onValueChange = { path = it },
                placeholder = "/sdcard/.../name.maildir",
            )
            Spacer(Modifier.height(8.dp))
            CheckRow(
                label = "Notify on new",
                selected = notifyOnNew,
                onSelect = { notifyOnNew = !notifyOnNew },
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
internal fun IdentityEditorScreen(vm: MainViewModel, editor: Screen.IdentityEditor) {
    val initial = editor.identityId?.let { vm.identity(it) }
    val identityId = remember(editor.identityId) {
        initial?.id ?: UUID.randomUUID().toString()
    }
    val hasSecret = remember(editor.identityId) { vm.hasStoredSecret(identityId) }
    var email by remember(editor.identityId) { mutableStateOf(initial?.email.orEmpty()) }
    var displayName by remember(editor.identityId) {
        mutableStateOf(initial?.displayName.orEmpty())
    }
    var signature by remember(editor.identityId) {
        mutableStateOf(initial?.signature.orEmpty())
    }
    var authMode by remember(editor.identityId) {
        mutableStateOf(initial?.authMode ?: AuthMode.STANDARD)
    }
    var host by remember(editor.identityId) {
        mutableStateOf(initial?.smtpHost.orEmpty())
    }
    var port by remember(editor.identityId) {
        mutableStateOf(initial?.smtpPort?.toString() ?: "587")
    }
    var security by remember(editor.identityId) {
        mutableStateOf(initial?.security ?: SmtpSecurity.STARTTLS)
    }
    var username by remember(editor.identityId) {
        mutableStateOf(initial?.username.orEmpty())
    }
    var tokenPath by remember(editor.identityId) {
        mutableStateOf(initial?.tokenFilePath.orEmpty())
    }
    var secret by remember(editor.identityId) { mutableStateOf("") }
    var secretVisible by remember(editor.identityId) { mutableStateOf(false) }
    var error by remember(editor.identityId) { mutableStateOf<String?>(null) }
    val paged = vm.config.pagedScrolling
    val scrollState = rememberScrollState()

    LaunchedEffect(editor.identityId) { vm.clearIdentityTest() }

    fun buildIdentity(): SenderIdentity = SenderIdentity(
        id = identityId,
        email = email,
        displayName = displayName,
        signature = signature,
        authMode = authMode,
        smtpHost = host,
        smtpPort = port.trim().toIntOrNull() ?: 0,
        security = security,
        username = username,
        tokenFilePath = tokenPath,
    )

    fun save(): Boolean {
        if (editor.identityId == null && email.isBlank()) return true
        val result = vm.saveIdentity(buildIdentity(), secret)
        return if (result == null) {
            true
        } else {
            error = result
            false
        }
    }

    BackHandler { if (save()) vm.back() }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (editor.identityId == null) "Add identity" else "Edit identity",
                onBack = { if (save()) vm.back() },
            )
        },
    ) { padding ->
        val base = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(scrollState, enabled = !paged)
            .padding(horizontal = ScreenPadding, vertical = 8.dp)
        val modifier = if (paged) base.pagedScroll(scrollState) else base
        Column(modifier = modifier) {
            FormField(
                label = "Email address",
                value = email,
                onValueChange = { email = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            FormField(
                label = "Display name",
                value = displayName,
                onValueChange = { displayName = it },
                placeholder = "Optional",
            )

            SectionHeader("Authentication", indent = 0.dp)
            CheckRow("Password", authMode == AuthMode.STANDARD) {
                authMode = AuthMode.STANDARD
            }
            CheckRow("XOAUTH2 (Google)", authMode == AuthMode.XOAUTH2) {
                authMode = AuthMode.XOAUTH2
                if (host.isBlank()) host = "smtp.gmail.com"
                if (port.isBlank() || port == "465") port = "587"
                security = SmtpSecurity.STARTTLS
                if (username.isBlank()) username = email
            }

            FormField(
                label = "SMTP host",
                value = host,
                onValueChange = { host = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            FormField(
                label = "SMTP port",
                value = port,
                onValueChange = { value -> port = value.filter { it.isDigit() } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            SectionHeader("Security", indent = 0.dp)
            for (option in listOf(SmtpSecurity.STARTTLS, SmtpSecurity.SSL, SmtpSecurity.NONE)) {
                CheckRow(
                    label = when (option) {
                        SmtpSecurity.STARTTLS -> "STARTTLS"
                        SmtpSecurity.SSL -> "SSL"
                        SmtpSecurity.NONE -> "None"
                    },
                    selected = security == option,
                ) { security = option }
            }

            SectionHeader("Credentials", indent = 0.dp)
            if (authMode == AuthMode.STANDARD) {
                FormField(
                    label = "Username",
                    value = username,
                    onValueChange = { username = it },
                )
                PasswordField(
                    label = "Password",
                    value = secret,
                    onValueChange = { secret = it },
                    placeholder = if (hasSecret) "Stored; leave blank to keep" else null,
                    visible = secretVisible,
                    onToggleVisible = { secretVisible = !secretVisible },
                )
            } else {
                FormField(
                    label = "Token file path",
                    value = tokenPath,
                    onValueChange = { tokenPath = it },
                    placeholder = "/sdcard/.../mail.example.token.gpg",
                )
                PasswordField(
                    label = "Token file passphrase",
                    value = secret,
                    onValueChange = { secret = it },
                    placeholder = if (hasSecret) "Stored; leave blank to keep" else null,
                    visible = secretVisible,
                    onToggleVisible = { secretVisible = !secretVisible },
                )
            }

            SectionHeader("Connection", indent = 0.dp)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .border(1.dp, Color.Black)
                        .clickable(enabled = vm.testingIdentity == null && !vm.sending) {
                            vm.testIdentityForm(buildIdentity(), secret)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("Test connection", fontSize = 16.sp)
                }
                val result = vm.identityTestResult
                if (vm.testingIdentity != null || result != null) {
                    Text(
                        when {
                            vm.testingIdentity != null -> "Testing..."
                            result == null -> ""
                            result.startsWith("Failed") ->
                                "Failed: " + result.removePrefix("Failed:").removePrefix("Failed: ").trim()
                            else -> "OK"
                        },
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f).padding(start = 10.dp),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }

            SectionHeader("Signature", indent = 0.dp)
            FormField(
                label = "Signature",
                value = signature,
                onValueChange = { signature = it },
                placeholder = "Appended to new messages, replies, and forwards",
                singleLine = false,
                minLines = 3,
            )

            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
