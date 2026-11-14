package com.gilgamesh.maildirt

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme


import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun ComposeScreen(vm: MainViewModel) {
    val seed = vm.composeSeed ?: return
    val identities = vm.identities()
    val identity = identities.firstOrNull { it.id == seed.identityId } ?: identities.firstOrNull()
    val context = LocalContext.current
    var to by remember { mutableStateOf(TextFieldValue(seed.to)) }
    var cc by remember { mutableStateOf(TextFieldValue(seed.cc)) }
    var bcc by remember { mutableStateOf(TextFieldValue(seed.bcc)) }
    var subject by remember { mutableStateOf(TextFieldValue(seed.subject)) }
    var bodyField by remember {
        mutableStateOf(TextFieldValue(seed.body, selection = TextRange(0)))
    }
    val body = bodyField.text
    var attachments by remember { mutableStateOf(seed.attachments) }
    var activeField by remember { mutableStateOf<String?>(null) }
    val sending = vm.sending
    val posting = vm.posting
    val paged = vm.config.pagedScrolling
    val scrollState = rememberScrollState()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            attachments = attachments + uris.mapNotNull { attachmentFor(context, it) }
        }
    }

    val fields = ComposeFields(
        identityId = identity?.id.orEmpty(),
        to = to.text,
        cc = cc.text,
        bcc = bcc.text,
        subject = subject.text,
        body = body,
    )
    val activeValue = when (activeField) {
        "to" -> to.text
        "cc" -> cc.text
        "bcc" -> bcc.text
        else -> ""
    }
    val activeCaret = when (activeField) {
        "to" -> to.selection.end
        "cc" -> cc.selection.end
        "bcc" -> bcc.selection.end
        else -> 0
    }
    val activeToken = MailText.addressToken(activeValue, activeCaret).text
    val suggestions = if (activeToken.isBlank()) {
        emptyList()
    } else {
        vm.addressSuggestions(activeToken)
    }

    BackHandler(enabled = true) {
        vm.postponeCompose(fields, attachments)
    }

    LaunchedEffect(vm.composeError) {
        if (vm.composeError != null) scrollState.animateScrollTo(0)
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = when {
                    seed.draftPath != null -> "Draft"
                    seed.subject.startsWith("Fwd:", true) -> "Forward"
                    seed.inReplyTo != null -> "Reply"
                    else -> "New message"
                },
                leading = {
                    BarIcon(
                        R.drawable.ic_draft,
                        "Save draft",
                        enabled = !posting && !sending,
                        tint = Color.White,
                    ) { vm.postponeCompose(fields, attachments) }
                },
                actions = {
                    BarIcon(
                        R.drawable.ic_send,
                        "Send",
                        enabled = !sending && !posting,
                        tint = Color.White,
                    ) { vm.sendCompose(fields, attachments) }
                    BarIcon(
                        R.drawable.ic_delete,
                        "Discard",
                        enabled = !sending && !posting,
                        tint = Color.White,
                    ) { vm.discardCompose() }
                },
            )
        },
    ) { padding ->
        val base = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(scrollState, enabled = !paged)
            .padding(horizontal = ScreenPadding, vertical = 2.dp)
        val modifier = if (paged) base.pagedScroll(scrollState) else base
        Column(modifier = modifier) {
            vm.composeError?.let { error ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Not sent", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        error,
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                }
            }
            ItemRow(
                onClick = { vm.openIdentityPicker(fields, attachments) },
                horizontalPadding = 0.dp,
                verticalPadding = 4.dp,
                minHeight = 36.dp,
                title = {
                    Text(
                        identity?.displayLabel ?: "Choose identity",
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                },
                trailing = { Text("\u203A", fontSize = 18.sp, lineHeight = 22.sp) },
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black.copy(alpha = 0.3f)))

            FormValueField(
                value = to,
                onValueChange = { to = it.withoutNewlines() },
                placeholder = "To",
                onFocus = { activeField = "to" },
            )
            if (activeField == "to") {
                for (suggestion in suggestions) {
                    SuggestionRow(suggestion) { to = to.autofilled(it); activeField = "to" }
                }
            }
            FormValueField(
                value = cc,
                onValueChange = { cc = it.withoutNewlines() },
                placeholder = "Cc",
                onFocus = { activeField = "cc" },
            )
            if (activeField == "cc") {
                for (suggestion in suggestions) {
                    SuggestionRow(suggestion) { cc = cc.autofilled(it); activeField = "cc" }
                }
            }
            FormValueField(
                value = bcc,
                onValueChange = { bcc = it.withoutNewlines() },
                placeholder = "Bcc",
                onFocus = { activeField = "bcc" },
            )
            if (activeField == "bcc") {
                for (suggestion in suggestions) {
                    SuggestionRow(suggestion) { bcc = bcc.autofilled(it); activeField = "bcc" }
                }
            }
            FormValueField(
                value = subject,
                onValueChange = { subject = it.withoutNewlines() },
                placeholder = "Subject",
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { picker.launch(arrayOf("*/*")) }
                    .heightIn(min = 36.dp)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_attach),
                    contentDescription = "Add attachment",
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    "Attach",
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                Text("\u203A", fontSize = 18.sp, lineHeight = 22.sp)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black.copy(alpha = 0.25f)))
            for ((index, attachment) in attachments.withIndex()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        attachment.name,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clickable {
                                attachments = attachments.filterIndexed { i, _ -> i != index }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text("\u00D7", fontSize = 16.sp)
                    }
                }
            }

            FormValueField(
                value = bodyField,
                onValueChange = { bodyField = it },
                placeholder = "Message",
                minLines = 8,
            )

            if (sending) {
                Spacer(Modifier.height(6.dp))
                Text("Sending...", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            if (posting) {
                Spacer(Modifier.height(6.dp))
                Text("Saving draft...", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SuggestionRow(suggestion: AddressEntry, onPick: (AddressEntry) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPick(suggestion) }
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (suggestion.name.isNotBlank()) {
                "${suggestion.name}  ${suggestion.address}"
            } else {
                suggestion.address
            },
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IdentityPickerScreen(vm: MainViewModel) {
    val identities = vm.identities()
    Scaffold(
        topBar = {
            AppTopBar(
                title = "From",
                onBack = { vm.back() },
            )
        },
    ) { padding ->
        if (identities.isEmpty()) {
            Text(
                "No sender identities configured.",
                modifier = Modifier.padding(padding).padding(ScreenPadding),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(identities, key = { it.id }) { identity ->
                    ListRow(
                        title = identity.displayLabel,
                        subtitle = if (identity.authMode == AuthMode.XOAUTH2) {
                            "XOAUTH2 · ${identity.smtpHost}"
                        } else {
                            "SMTP · ${identity.smtpHost}"
                        },
                        onClick = { vm.chooseIdentity(identity.id) },
                    )
                }
            }
        }
    }
}

/** Recipient text never takes literal newlines; wrapping is display-only. */
internal fun TextFieldValue.withoutNewlines(): TextFieldValue {
    if (!text.contains('\n')) return this
    val next = text.replace("\n", "")
    return copy(text = next, selection = TextRange(selection.end.coerceAtMost(next.length)))
}

/** Autocomplete replacement of the token at the caret, leaving the caret after it. */
internal fun TextFieldValue.autofilled(entry: AddressEntry): TextFieldValue {
    val address = MailText.formatAddress(entry.name, entry.address)
    val token = MailText.addressToken(text, selection.end)
    val next = text.substring(0, token.start) + address + text.substring(token.end)
    return copy(text = next, selection = TextRange(token.start + address.length))
}

internal fun attachmentFor(context: Context, uri: Uri): OutgoingAttachment? = runCatching {
    runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    }
    val name = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: uri.lastPathSegment ?: "attachment"
    val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
    OutgoingAttachment(uri, name, mimeType)
}.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarReplyScreen(vm: MainViewModel) {
    val invite = vm.parsed?.calendar
    val identities = vm.identities()
    val sending = vm.calendarReplySending
    val error = vm.calendarReplyError
    val paged = vm.config.pagedScrolling
    val scrollState = rememberScrollState()
    val detected = remember(invite?.uid, identities) {
        invite?.attendees?.let { attendees ->
            val emails = attendees.map { it.email.trim().lowercase() }.toSet()
            identities.firstOrNull { it.email.trim().lowercase() in emails }?.id
        } ?: identities.firstOrNull()?.id
    }
    var response by remember(invite?.uid) { mutableStateOf(CalendarResponseState.ACCEPTED) }
    var selectedIdentityId by remember(invite?.uid, identities) { mutableStateOf(detected) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Invitation",
                onBack = { vm.back() },
                actions = {
                    IconButton(
                        onClick = {
                            val id = selectedIdentityId ?: return@IconButton
                            vm.sendCalendarReply(id, response)
                        },
                        enabled = !sending && invite?.canRespond == true && selectedIdentityId != null,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_send),
                            contentDescription = "Send response",
                        )
                    }
                },
            )
        },
    ) { padding ->
        val base = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(scrollState, enabled = !paged)
            .padding(horizontal = ScreenPadding, vertical = 8.dp)
        val columnModifier = if (paged) base.pagedScroll(scrollState) else base

        Column(modifier = columnModifier) {
            if (invite == null || !invite.canRespond) {
                Text("No replyable invitation in this message.", style = MaterialTheme.typography.bodyLarge)
                return@Column
            }

            Text(invite.summary, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))

            val organizer = if (invite.organizerName.isBlank()) {
                invite.organizerEmail
            } else {
                "${invite.organizerName} <${invite.organizerEmail}>"
            }
            InviteDetail("From", organizer)
            val whenText = buildString {
                append(invite.start)
                invite.end?.let { append("  –  ").append(it) }
                invite.duration?.let { if (invite.end == null) append("  (").append(it).append(")") }
            }
            InviteDetail("When", whenText)
            if (invite.location.isNotBlank()) InviteDetail("Where", invite.location)
            if (invite.attendees.isNotEmpty()) {
                InviteDetail(
                    "Invited",
                    invite.attendees.joinToString("\n") { attendee ->
                        if (attendee.name.isBlank()) attendee.email
                        else "${attendee.name} <${attendee.email}>"
                    },
                )
            }
            if (invite.description.isNotBlank()) {
                InviteDetail("Details", invite.description.trim())
            }

            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(error, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
            SectionHeader("Your response", indent = 0.dp)
            for (state in CalendarResponseState.entries) {
                CheckRow(
                    label = state.label,
                    selected = response == state,
                    enabled = !sending,
                    onSelect = { response = state },
                )
            }

            Spacer(Modifier.height(16.dp))
            SectionHeader("Respond as", indent = 0.dp)
            if (identities.isEmpty()) {
                Text("No sender identities configured.", style = MaterialTheme.typography.bodyLarge)
            }
            for (identity in identities) {
                CheckRow(
                    label = identity.displayLabel,
                    selected = identity.id == selectedIdentityId,
                    enabled = !sending,
                    onSelect = { selectedIdentityId = identity.id },
                )
            }

            if (sending) {
                Spacer(Modifier.height(12.dp))
                Text("Sending response...", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun InviteDetail(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.width(72.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

