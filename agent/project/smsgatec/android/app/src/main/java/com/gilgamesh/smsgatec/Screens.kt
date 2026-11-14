package com.gilgamesh.smsgatec

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SmsgatecApp(
    vm: AppViewModel,
    state: UiState,
    onPickAttachment: () -> Unit,
    onSaveAttachment: (String) -> Unit,
) {
    val palette = LocalEink.current
    val screenStates = rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize().background(palette.bg)) {
        when (val screen = state.screen) {
            Screen.Conversations -> screenStates.SaveableStateProvider("conversations") {
                ConversationsScreen(vm, state)
            }
            is Screen.Thread -> screenStates.SaveableStateProvider("thread:${screen.number}") {
                ThreadScreen(vm, state, screen, onPickAttachment)
            }
            is Screen.AttachmentView -> screenStates.SaveableStateProvider(
                "attachment:${screen.messageKey}:${screen.partIndex}",
            ) {
                AttachmentScreen(vm, state, onSaveAttachment)
            }
            Screen.Settings -> screenStates.SaveableStateProvider("settings") {
                SettingsScreen(vm, state)
            }
            is Screen.AccountEditor -> screenStates.SaveableStateProvider("account:${screen.id}") {
                AccountEditorScreen(vm, state, screen.id)
            }
        }
    }
}

@Composable
private fun ConversationsScreen(vm: AppViewModel, state: UiState) {
    val palette = LocalEink.current
    var accountMenu by remember { mutableStateOf(false) }
    var actionsMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var preSearchIndex by rememberSaveable { mutableIntStateOf(0) }
    var preSearchOffset by rememberSaveable { mutableIntStateOf(0) }
    var wasSearching by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.searching) {
        if (wasSearching && !state.searching) {
            listState.scrollToItem(preSearchIndex, preSearchOffset)
        }
        wasSearching = state.searching
    }
    Column(Modifier.fillMaxSize()) {
        if (state.searching) {
            SearchTopBar(state.query, vm::setQuery, vm::clearSearch)
        } else {
            EinkTopBar(
                title = state.accountName,
                onTitleClick = if (state.accounts.size > 1) {
                    { accountMenu = true }
                } else {
                    null
                },
                actions = listOf(
                    TopAction(R.drawable.ic_search, "Search") {
                        // Remember the unfiltered position before search narrows the list.
                        preSearchIndex = listState.firstVisibleItemIndex
                        preSearchOffset = listState.firstVisibleItemScrollOffset
                        vm.toggleSearch()
                    },
                    TopAction(R.drawable.ic_add, "New message") { vm.openNewThread() },
                ),
                titleMenu = {
                    EinkMenu(
                        expanded = accountMenu,
                        onDismissRequest = { accountMenu = false },
                    ) {
                        for (account in state.accounts) {
                            EinkMenuItem(
                                text = account.name,
                                trailingIcon = if (account.id == state.config.activeAccount) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = "Current account",
                                            tint = palette.fg,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    accountMenu = false
                                    vm.selectAccount(account.id)
                                },
                            )
                        }
                    }
                },
                trailing = {
                    Box {
                        IconAction(R.drawable.ic_more_vert, "More") { actionsMenu = true }
                        EinkMenu(
                            expanded = actionsMenu,
                            onDismissRequest = { actionsMenu = false },
                        ) {
                            EinkMenuItem("Refresh") {
                                actionsMenu = false
                                vm.syncNow(full = true)
                            }
                            EinkMenuItem("Settings") {
                                actionsMenu = false
                                vm.openScreen(Screen.Settings)
                            }
                        }
                    }
                },
            )
        }
        Box(Modifier.weight(1f)) {
            if (!state.hasAccounts) {
                EmptyAction(
                    "No gateway account yet. Add the SMSGate server address and credentials.",
                    "Open Settings",
                ) { vm.openScreen(Screen.Settings) }
            } else {
                EinkList(
                    entries = state.threads,
                    paged = state.config.pagedScrolling,
                    state = listState,
                    empty = if (state.searching && state.query.isNotEmpty()) {
                        "No conversations match this search."
                    } else {
                        "No messages yet. Refresh to read the gateway history."
                    },
                    itemKey = { it.number },
                ) { row ->
                    ConversationRow(row) { vm.openThread(row.number) }
                }
            }
        }
        EinkStatusBar(state)
    }
}

@Composable
private fun ConversationRow(row: ThreadRow, onClick: () -> Unit) {
    val palette = LocalEink.current
    Column(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = ScreenPadding, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = row.name,
                color = palette.fg,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(4.dp))
            Text(row.time, color = palette.fg, fontSize = 11.sp, fontStyle = FontStyle.Italic)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (row.hasMedia) {
                Icon(
                    painter = painterResource(R.drawable.ic_attachment),
                    contentDescription = "Attachment",
                    tint = palette.fg,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = row.snippet,
                color = palette.fg,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (row.state.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    row.state,
                    color = palette.fg,
                    fontSize = 11.sp,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ThreadScreen(
    vm: AppViewModel,
    state: UiState,
    screen: Screen.Thread,
    onPickAttachment: () -> Unit,
) {
    val palette = LocalEink.current
    val nameMap = remember(state.contactRows) {
        state.contactRows.associate { it.number to it.name }
    }
    Column(Modifier.fillMaxSize()) {
        if (state.searching) {
            SearchTopBar(state.query, vm::setQuery, vm::clearSearch)
        } else {
            EinkTopBar(
                title = if (screen.newThread) "New message" else state.currentName.ifEmpty { screen.number },
                onBack = { vm.back() },
                actions = listOf(
                    TopAction(R.drawable.ic_search, "Search messages") { vm.toggleSearch() },
                ),
            )
        }
        Box(Modifier.weight(1f)) {
            EinkList(
                entries = state.threadMessages,
                paged = state.config.pagedScrolling,
                empty = if (state.searching && state.query.isNotEmpty()) {
                    "No messages match this search."
                } else if (screen.newThread) {
                    "Write the first message below."
                } else {
                    "No messages yet."
                },
                scrollToEndRequest = state.threadScrollRequest,
                itemKey = { it.key },
            ) { message ->
                MessageBlock(message, state.currentName, nameMap) { index ->
                    vm.openAttachment(message.key, index)
                }
            }
        }
        if (!state.searching) {
            InlineComposer(vm, state, screen, nameMap, onPickAttachment)
        }
    }
}

@Composable
private fun InlineComposer(
    vm: AppViewModel,
    state: UiState,
    screen: Screen.Thread,
    nameMap: Map<String, String>,
    onPickAttachment: () -> Unit,
) {
    val palette = LocalEink.current
    val compose = state.compose
    val suggestions = remember(screen.newThread, compose.number, state.contactRows) {
        if (screen.newThread && compose.number.isNotBlank() && recipient(compose.number) == null) {
            val query = compose.number.lowercase()
            val qDigits = digits(query)
            state.contactRows.filter {
                it.name.lowercase().contains(query) ||
                    (qDigits.isNotEmpty() && digits(it.number).contains(qDigits))
            }.take(5)
        } else {
            emptyList()
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(palette.bg)
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.fg))
        FormError(compose.error)
        if (compose.sending) {
            Text(
                "Sending…",
                color = palette.fg,
                fontSize = 13.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 2.dp),
            )
        }
        if (screen.newThread) {
            for ((index, number) in compose.recipients.withIndex()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = ScreenPadding, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        nameMap[number] ?: number,
                        color = palette.fg,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconAction(R.drawable.ic_close, "Remove recipient") {
                        vm.removeComposeRecipient(index)
                    }
                }
            }
            FormField(
                label = if (compose.recipients.isEmpty()) "To" else "Add recipient",
                value = compose.number,
                onValueChange = vm::setComposeNumber,
                placeholder = "+12025550123",
            )
            for (match in suggestions) {
                SectionRow(match.name, value = match.number) {
                    vm.addComposeRecipient(match.number)
                }
            }
            val typed = recipient(compose.number)
            if (typed != null && compose.recipients.none { phoneKey(it) == phoneKey(typed) }) {
                SectionRow("Add recipient", value = typed) {
                    vm.addComposeRecipient(typed)
                }
            }
        }
        if (compose.mms) {
            FormField(
                label = "Subject",
                value = compose.subject,
                onValueChange = vm::setComposeSubject,
                placeholder = "Optional",
            )
            for ((index, file) in compose.attachments.withIndex()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = ScreenPadding, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_attachment),
                        contentDescription = null,
                        tint = palette.fg,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        file.name,
                        color = palette.fg,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        sizeLabel(file.size),
                        color = palette.fg,
                        fontSize = 11.sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    IconAction(R.drawable.ic_close, "Remove attachment") {
                        vm.removeAttachment(index)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(Modifier.padding(start = 4.dp, bottom = 8.dp)) {
                ModeChip(
                    label = if (compose.mms) "MMS" else "SMS",
                    active = compose.mms,
                    onClick = { vm.toggleMms() },
                )
            }
            Box(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 8.dp)
            ) {
                if (compose.text.isEmpty()) {
                    Text(
                        "Message",
                        color = palette.fg,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontStyle = FontStyle.Italic,
                    )
                }
                BasicTextField(
                    value = compose.text,
                    onValueChange = vm::setComposeText,
                    minLines = 1,
                    maxLines = 5,
                    textStyle = TextStyle(color = palette.fg, fontSize = 16.sp, lineHeight = 22.sp),
                    cursorBrush = SolidColor(palette.fg),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (compose.mms) {
                IconAction(R.drawable.ic_attachment, "Add attachment", onClick = onPickAttachment)
            }
            IconAction(
                iconRes = R.drawable.ic_send,
                description = "Send",
                enabled = !compose.sending &&
                    (compose.text.isNotBlank() || compose.attachments.isNotEmpty()) &&
                    (compose.recipients.isNotEmpty() || recipient(compose.number) != null),
                onClick = { vm.send() },
            )
        }
    }
}


@Composable
private fun ModeChip(label: String, active: Boolean, onClick: () -> Unit) {
    val palette = LocalEink.current
    Box(
        Modifier
            .height(30.dp)
            .background(if (active) palette.fg else palette.bg)
            .border(1.dp, palette.fg)
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) palette.bg else palette.fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun AttachmentLine(part: Attachment, fillWidth: Boolean, onClick: () -> Unit) {
    val palette = LocalEink.current
    val rowModifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier
    Row(
        rowModifier.clickable { onClick() }.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_attachment),
            contentDescription = "Open attachment",
            tint = palette.fg,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = safeName(part.name, part.contentType),
            color = palette.fg,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (fillWidth) Modifier.weight(1f) else Modifier.widthIn(max = 200.dp),
        )
        if (part.size > 0) {
            Text(
                sizeLabel(part.size),
                color = palette.fg,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun MessageBlock(
    message: Message,
    contactName: String,
    nameMap: Map<String, String>,
    onOpenMedia: (Int) -> Unit,
) {
    val palette = LocalEink.current
    val outgoing = message.direction == "out"
    val textAlign = if (outgoing) TextAlign.End else TextAlign.Start
    val headerName = when {
        outgoing -> "You"
        message.isGroup && message.sender.isNotEmpty() ->
            nameMap[message.sender] ?: message.sender
        else -> contactName.ifEmpty { message.number }
    }
    val showSubject = message.subject.isNotEmpty()
    val showText = message.text.isNotEmpty() && message.text != message.subject
    val hasContent = showSubject || showText || message.media.isNotEmpty()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(
                start = if (outgoing) 48.dp else 12.dp,
                end = if (outgoing) 12.dp else 48.dp,
                top = 4.dp,
                bottom = 4.dp,
            ),
        horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = headerName,
                color = palette.fg,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (outgoing) Modifier else Modifier.weight(1f, fill = false),
            )
            Text(
                " · ${message.dateLabel()}",
                color = palette.fg,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                maxLines = 1,
            )
            if (message.type.startsWith("MMS")) {
                Text(" · MMS", color = palette.fg, fontSize = 11.sp, fontStyle = FontStyle.Italic)
            }
            if (outgoing && message.state.isNotEmpty()) {
                Text(" · ${message.state}", color = palette.fg, fontSize = 11.sp, fontStyle = FontStyle.Italic)
            }
        }
        if (hasContent) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .border(1.dp, palette.fg)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
            ) {
                if (showSubject) {
                    Text(
                        text = message.subject,
                        color = palette.fg,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = textAlign,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (showText) {
                    SelectionContainer {
                        Text(
                            text = message.text,
                            color = palette.fg,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            textAlign = textAlign,
                            modifier = Modifier.fillMaxWidth().padding(top = if (showSubject) 2.dp else 0.dp),
                        )
                    }
                }
                for ((index, part) in message.media.withIndex()) {
                    AttachmentLine(
                        part = part,
                        fillWidth = !outgoing,
                        onClick = { onOpenMedia(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentScreen(vm: AppViewModel, state: UiState, onSave: (String) -> Unit) {
    val palette = LocalEink.current
    val attachment = state.attachment ?: return
    val unavailable = when {
        attachment.busy -> "Downloading…"
        attachment.error.isNotEmpty() -> attachment.error
        else -> "Attachment is not available yet"
    }
    Column(Modifier.fillMaxSize()) {
        EinkTopBar(title = "Attachment", onBack = { vm.back() })
        EinkScrollColumn(paged = state.config.pagedScrolling, modifier = Modifier.weight(1f)) {
            Text(
                safeName(attachment.part.name, attachment.part.contentType),
                color = palette.fg,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 8.dp),
            )
            Text(
                "${attachment.part.contentType.ifEmpty { "unknown type" }} · " +
                    if (attachment.part.size > 0) sizeLabel(attachment.part.size) else "size unknown",
                color = palette.fg,
                fontSize = 12.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding),
            )
            Text(
                "Message: ${attachment.message.dateLabel()} · " +
                    if (attachment.message.direction == "out") {
                        "You"
                    } else {
                        state.currentName.ifEmpty { attachment.message.number }
                    },
                color = palette.fg,
                fontSize = 12.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 4.dp),
            )
            if (attachment.busy) {
                Text(
                    "Downloading…",
                    color = palette.fg,
                    fontSize = 14.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(ScreenPadding),
                )
            }
            if (attachment.error.isNotEmpty()) {
                FormError(attachment.error)
            }
            Spacer(Modifier.height(8.dp))
            SectionRow("Open", icon = R.drawable.ic_open, onClick = {
                val path = attachment.path
                if (path != null) vm.markOpen(path) else vm.notice(unavailable)
            })
            SectionRow("Save", icon = R.drawable.ic_download, onClick = {
                val path = attachment.path
                if (path != null) onSave(attachment.part.name) else vm.notice(unavailable)
            })
        }
        EinkStatusBar(state)
    }
}
