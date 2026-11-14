package com.gilgamesh.smsgatec

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private val SHORT_DATE = DateStampFormat.withZone(ZoneId.systemDefault())

sealed class Screen {
    data object Conversations : Screen()
    data class Thread(val number: String, val newThread: Boolean = false) : Screen()
    data class AttachmentView(val messageKey: String, val partIndex: Int) : Screen()
    data object Settings : Screen()
    data class AccountEditor(val id: String?) : Screen()
}

data class ComposeState(
    val number: String = "",
    val recipients: List<String> = emptyList(),
    val text: String = "",
    val subject: String = "",
    val attachments: List<PendingAttachment> = emptyList(),
    val mms: Boolean = false,
    val error: String = "",
    val sending: Boolean = false,
)

data class ThreadRow(
    val number: String,
    val name: String,
    val snippet: String,
    val time: String,
    val state: String,
    val hasMedia: Boolean,
)

data class ContactRow(val number: String, val name: String)

data class AttachmentUi(
    val message: Message,
    val part: Attachment,
    val path: String? = null,
    val busy: Boolean = false,
    val error: String = "",
)

data class UiState(
    val screen: Screen = Screen.Conversations,
    val threads: List<ThreadRow> = emptyList(),
    val contactRows: List<ContactRow> = emptyList(),
    val threadMessages: List<Message> = emptyList(),
    val threadScrollRequest: Long = 0,
    val currentNumber: String = "",
    val currentName: String = "",
    val query: String = "",
    val searching: Boolean = false,
    val status: String = "",
    val connected: Boolean = false,
    val lastSync: Instant? = null,
    val accountName: String = "",
    val accounts: List<Account> = emptyList(),
    val config: Config = Config(),
    val compose: ComposeState = ComposeState(),
    val attachment: AttachmentUi? = null,
    val openPath: String? = null,
    val notice: String = "",
    val messageCount: Int = 0,
    val contactCount: Int = 0,
    val hasAccounts: Boolean = false,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = Repository(application)
    private var contacts: Map<String, Contact> = emptyMap()
    private data class Derived(
        val latest: Map<String, Message>,
        val byConversation: Map<String, List<Message>>,
        val byKey: Map<String, Message>,
    )

    private var derivedRevision = -1L
    private var derivedCache: Derived? = null
    private var contactRowsFor: Map<String, Contact>? = null
    private var contactRowsCache: List<ContactRow> = emptyList()

    /** One pass over the store's cached snapshot, reused until it changes. */
    private fun derived(): Derived {
        val revision = repo.revision
        derivedCache?.let { if (derivedRevision == revision) return it }
        val records = repo.messages()
        val byConversation = HashMap<String, MutableList<Message>>()
        val byKey = HashMap<String, Message>(records.size)
        for (message in records) {
            byConversation.getOrPut(message.conversationKey) { mutableListOf() }.add(message)
            byKey[message.key] = message
        }
        // Sort each thread once per store revision instead of on every publish.
        for (messages in byConversation.values) messages.sortWith(ThreadOrder)
        val result = Derived(latestByConversation(records), byConversation, byKey)
        derivedRevision = revision
        derivedCache = result
        return result
    }

    private fun contactRows(): List<ContactRow> {
        val source = contacts
        if (contactRowsFor === source) return contactRowsCache
        val rows = source.map { (number, contact) -> ContactRow(number, contact.name) }
            .sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }, { it.number }))
        contactRowsFor = source
        contactRowsCache = rows
        return rows
    }

    private class ContactIndex(val byTail: Map<String, Contact>, val ambiguous: Set<String>)

    private var contactIndexFor: Map<String, Contact>? = null
    private var contactIndexCache: ContactIndex? = null

    /** Last-ten-digit index so a name lookup is O(1) rather than a scan. */
    private fun contactIndex(): ContactIndex {
        val source = contacts
        contactIndexCache?.let { if (contactIndexFor === source) return it }
        val byTail = HashMap<String, Contact>()
        val ambiguous = HashSet<String>()
        for ((number, contact) in source) {
            val value = digits(number)
            if (value.length < 10) continue
            val tail = value.takeLast(10)
            val old = byTail.putIfAbsent(tail, contact)
            if (old != null && old.name != contact.name) ambiguous.add(tail)
        }
        val index = ContactIndex(byTail, ambiguous)
        contactIndexFor = source
        contactIndexCache = index
        return index
    }
    private var aliases: Set<String> = emptySet()
    private val drafts = mutableMapOf<String, ComposeState>()
    private val threadScrollRequests = mutableMapOf<String, Long>()

    /** Incremented only by navigation that should land on the newest message. */
    private fun requestThreadScroll(key: String) {
        threadScrollRequests[key] = (threadScrollRequests[key] ?: 0L) + 1L
    }

    var state by mutableStateOf(UiState())
        private set

    private var updatesJob: Job? = null
    private var queryJob: Job? = null
    private var syncing = false
    private var session = 0L
    private var sending = false
    private var eventChannel: Channel<PushEvent>? = null

    init {
        repo.config.accounts.forEach { account ->
            if (repo.password(account.id).isNullOrEmpty()) {
                notice("Set a password for ${account.name}")
            }
        }
        publish()
        refreshContacts()
        val active = repo.activeAccount()
        if (active != null && repo.password(active.id) != null) {
            startUpdates()
            syncNow(full = false)
        }
    }

    fun notice(message: String) {
        state = state.copy(status = message, notice = message)
        viewModelScope.launch {
            delay(8000)
            if (state.notice == message) state = state.copy(notice = "", status = "")
        }
    }

    private fun publish(extra: (UiState) -> UiState = { it }) {
        val base = snapshot()
        state = extra(base)
    }

    private fun snapshot(): UiState {
        val derived = derived()
        val account = repo.activeAccount()
        val query = state.query
        val searching = state.searching
        val queryLower = query.lowercase(Locale.ROOT)
        val latest = derived.latest
        // The conversation list is not visible from a thread, attachment,
        // settings, or account editor, so defer this rebuild until we return.
        val threadRows = if (state.screen == Screen.Conversations) {
            latest.map { (key, m) ->
                ThreadRow(
                    number = key,
                    name = conversationName(key, m),
                    snippet = snippet(m),
                    time = shortTime(m),
                    state = if (m.direction == "out") m.state else "",
                    hasMedia = m.media.isNotEmpty(),
                )
            }.sortedWith(compareByDescending<ThreadRow> { latest[it.number]?.stamp() ?: Instant.EPOCH }
                .thenByDescending { it.number })
                .filter { row ->
                    !searching || query.isBlank() ||
                        row.name.lowercase(Locale.ROOT).contains(queryLower) ||
                        row.number.contains(query) || aliases.contains(row.number)
                }
        } else {
            state.threads
        }
        val threadMessages = derived.byConversation[state.currentNumber].orEmpty()
            .filter {
                !searching || query.isBlank() ||
                    it.text.lowercase(Locale.ROOT).contains(queryLower)
            }
        val current = state.currentNumber
        return state.copy(
            threads = threadRows,
            contactRows = contactRows(),
            threadMessages = threadMessages,
            threadScrollRequest = threadScrollRequests[current] ?: 0L,
            currentName = if (current.isNotEmpty()) {
                val sample = derived.byConversation[current]?.firstOrNull()
                conversationName(current, sample)
            } else {
                ""
            },
            accountName = account?.name ?: "No account",
            accounts = repo.config.accounts,
            config = repo.config,
            connected = repo.connected,
            lastSync = repo.lastSync,
            messageCount = repo.messageCount(),
            contactCount = contacts.size,
            hasAccounts = repo.config.accounts.isNotEmpty(),
        )
    }

    private fun contactFor(number: String): Contact? {
        contacts[number]?.let { return it }
        val value = digits(number)
        if (value.length < 10) return null
        val tail = value.takeLast(10)
        val index = contactIndex()
        return if (tail in index.ambiguous) null else index.byTail[tail]
    }

    private fun conversationName(key: String, sample: Message?): String {
        if (sample?.isGroup == true) {
            if (sample.groupName.isNotBlank()) return sample.groupName
            val names = sample.participants.map { contactFor(it)?.name ?: it }.distinct()
            if (names.isEmpty()) return "Group"
            if (names.size == 1) {
                return if (sample.participants.size <= 1) "Group"
                else "Group · ${sample.participants.size} people"
            }
            val shown = names.take(3).joinToString(", ")
            return if (names.size > 3) "$shown +${names.size - 3}" else shown
        }
        return contactFor(key)?.name ?: key
    }

    private fun snippet(m: Message): String {
        val prefix = when {
            m.direction == "out" -> "You: "
            m.isGroup && m.sender.isNotEmpty() -> (contactFor(m.sender)?.name ?: m.sender) + ": "
            else -> ""
        }
        val body = m.text.replace('\n', ' ').ifBlank { if (m.media.isNotEmpty()) "[attachment]" else "" }
        return prefix + body
    }

    private fun shortTime(m: Message): String {
        val stamp = m.stamp() ?: return ""
        val now = Instant.now()
        val minutes = java.time.Duration.between(stamp, now).toMinutes()
        return when {
            minutes < 1 -> "now"
            minutes < 60 -> "${minutes}m"
            minutes < 60 * 24 -> "${minutes / 60}h"
            minutes < 60 * 24 * 7 -> "${minutes / (60 * 24)}d"
            else -> SHORT_DATE.format(stamp)
        }
    }

    fun refreshContacts() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { runCatching { repo.contacts() }.getOrDefault(emptyMap()) }
            contacts = loaded
            publish()
        }
    }

    private fun startUpdates() {
        // Invalidate results from work started for the previous account/config.
        session++
        syncing = false
        updatesJob?.cancel()
        eventChannel?.close()
        eventChannel = null
        updatesJob = viewModelScope.launch {
            launchReconcile()
            if (withContext(Dispatchers.IO) { repo.supportsEventStream() }) {
                launchEventStream()
            }
            // Without an event stream the reconcile loop above is the only
            // periodic update path; there is no polling mode.
        }
    }

    private fun kotlinx.coroutines.CoroutineScope.launchReconcile() {
        launch {
            while (isActive) {
                delay(repo.config.reconcileSeconds.coerceAtLeast(60) * 1000L)
                if (!syncing && !sending) syncNow(full = false)
            }
        }
    }

    private fun kotlinx.coroutines.CoroutineScope.launchEventStream() {
        val channel = Channel<PushEvent>(Channel.UNLIMITED)
        eventChannel = channel
        launch {
            while (isActive) {
                val gateway = repo.gateway
                if (gateway == null) break
                try {
                    withContext(Dispatchers.IO) {
                        gateway.streamEvents(30) { event ->
                            channel.trySend(event)
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    repo.connected = false
                    publish()
                }
                delay(5000)
            }
        }
        launch {
            val batch = mutableListOf<PushEvent>()
            while (isActive) {
                batch.add(channel.receive())
                delay(250)
                while (batch.size < 256) {
                    val next = channel.tryReceive().getOrNull() ?: break
                    batch.add(next)
                }
                val events = batch.toList()
                batch.clear()
                processEvents(events, session)
            }
        }
    }

    private suspend fun processEvents(events: List<PushEvent>, startedSession: Long) {
        val outcome = withContext(Dispatchers.IO) {
            runCatching { repo.eventMessages(events) }
        }
        if (startedSession != session) return
        outcome.onSuccess { result ->
            repo.connected = true
            contacts = withContext(Dispatchers.IO) { runCatching { repo.contacts() }.getOrDefault(contacts) }
            applyAdoptions(result.adopted)
            publish()
            if (result.fullSync) syncNow(full = true)
        }.onFailure {
            repo.connected = false
            publish()
            notice(it.message ?: "Update failed")
        }
    }

    private fun applyAdoptions(adopted: Map<String, String>) {
        if (adopted.isEmpty()) return
        val current = state.currentNumber
        val real = adopted[current] ?: return
        requestThreadScroll(real)
        state = state.copy(screen = Screen.Thread(real), currentNumber = real)
    }

    fun syncNow(full: Boolean) {
        if (syncing) {
            notice("Already refreshing")
            return
        }
        val account = repo.activeAccount() ?: return
        if (repo.password(account.id).isNullOrEmpty()) {
            notice("Set the account password in Settings")
            return
        }
        val startedSession = session
        syncing = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.sync(full) } }
            if (startedSession != session) return@launch
            syncing = false
            result.onSuccess { outcome ->
                contacts = outcome.contacts
                applyAdoptions(outcome.adopted)
                publish()
            }.onFailure {
                repo.connected = false
                publish()
                notice(it.message ?: "Refresh failed")
            }
        }
    }

    // ---- Navigation ----

    fun openThread(number: String) {
        val sample = derived().byConversation[number]?.firstOrNull()
        val group = sample?.isGroup == true
        requestThreadScroll(number)
        state = state.copy(
            screen = Screen.Thread(number, newThread = false),
            currentNumber = number,
            compose = drafts[number]?.copy(sending = false) ?: ComposeState(
                number = if (group) "" else number,
                recipients = if (group) sample?.participants.orEmpty() else listOf(number),
            ),
            query = "", searching = false,
        )
        publish()
    }

    fun openNewThread() {
        requestThreadScroll("")
        state = state.copy(
            screen = Screen.Thread("", newThread = true),
            currentNumber = "",
            compose = drafts[""]?.copy(sending = false, error = "") ?: ComposeState(),
            query = "", searching = false,
        )
        publish()
    }

    fun openAttachment(messageKey: String, partIndex: Int) {
        val message = derived().byKey[messageKey] ?: return
        val part = message.media.getOrNull(partIndex) ?: return
        val existing = part.localPath
        val cached = existing.isNotEmpty() && File(existing).exists()
        state = state.copy(
            screen = Screen.AttachmentView(messageKey, partIndex),
            attachment = if (cached) {
                AttachmentUi(message, part, path = existing)
            } else {
                AttachmentUi(message, part, busy = true)
            },
        )
        if (cached) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.ensureMedia(message, part) } }
            result.onSuccess { path ->
                val size = File(path).length()
                publish {
                    val shown = it.attachment
                    if (shown != null && shown.message.key == message.key && shown.part == part) {
                        it.copy(
                            attachment = shown.copy(
                                path = path,
                                busy = false,
                                part = shown.part.copy(size = size),
                            ),
                        )
                    } else {
                        it
                    }
                }
            }.onFailure { failure ->
                publish {
                    val shown = it.attachment
                    if (shown != null && shown.message.key == message.key && shown.part == part) {
                        it.copy(attachment = shown.copy(busy = false, error = failure.message ?: "Download failed"))
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun openScreen(screen: Screen) {
        state = state.copy(screen = screen, query = "", searching = false)
        publish()
    }

    fun back() {
        when (val screen = state.screen) {
            is Screen.Thread -> {
                val key = screen.number
                if (state.compose.text.isNotBlank() || state.compose.attachments.isNotEmpty() ||
                    state.compose.subject.isNotBlank() || state.compose.recipients.isNotEmpty() ||
                    state.compose.number.isNotBlank()
                ) {
                    drafts[key] = state.compose.copy(sending = false, error = "")
                } else {
                    drafts.remove(key)
                }
                state = state.copy(screen = Screen.Conversations, currentNumber = "", compose = ComposeState(), query = "", searching = false)
                publish()
            }
            is Screen.AttachmentView -> {
                val number = state.attachment?.message?.number.orEmpty()
                state = state.copy(
                    screen = Screen.Thread(number), currentNumber = number,
                    attachment = null, query = "", searching = false,
                )
                publish()
            }
            is Screen.AccountEditor -> openScreen(Screen.Settings)
            Screen.Settings -> openScreen(Screen.Conversations)
            Screen.Conversations -> Unit
        }
    }

    fun setQuery(query: String) {
        state = state.copy(query = query)
        queryJob?.cancel()
        queryJob = viewModelScope.launch {
            delay(250)
            if (state.screen is Screen.Thread) {
                // Thread search only filters message text; contact aliases are
                // only used by the conversation list.
                publish()
                return@launch
            }
            val requested = state.query
            val filtered = withContext(Dispatchers.IO) {
                runCatching { if (requested.isBlank()) repo.contacts() else repo.contacts(requested) }
                    .getOrDefault(contacts)
            }
            if (state.query != requested) return@launch
            aliases = filtered.keys
            if (requested.isBlank()) contacts = filtered
            publish()
        }
    }

    fun toggleSearch() {
        queryJob?.cancel()
        state = state.copy(searching = !state.searching, query = "")
        aliases = emptySet()
        publish()
    }

    fun clearSearch() {
        queryJob?.cancel()
        state = state.copy(searching = false, query = "")
        aliases = emptySet()
        publish()
    }

    // ---- Inline compose ----

    private fun updateCompose(block: (ComposeState) -> ComposeState) {
        state = state.copy(compose = block(state.compose))
    }

    fun setComposeNumber(value: String) = updateCompose { it.copy(number = value, error = "") }

    fun addComposeRecipient(value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return
        updateCompose {
            if (it.recipients.any { r -> phoneKey(r) == phoneKey(trimmed) }) {
                it.copy(number = "", error = "")
            } else {
                it.copy(recipients = it.recipients + trimmed, number = "", error = "")
            }
        }
    }

    fun removeComposeRecipient(index: Int) = updateCompose {
        it.copy(recipients = it.recipients.filterIndexed { i, _ -> i != index })
    }
    fun setComposeText(value: String) = updateCompose { it.copy(text = value, error = "") }
    fun setComposeSubject(value: String) = updateCompose {
        it.copy(subject = value, mms = true, error = "")
    }

    fun toggleMms() = updateCompose {
        if (it.mms) it.copy(mms = false, subject = "", attachments = emptyList(), error = "")
        else it.copy(mms = true, error = "")
    }

    fun removeAttachment(index: Int) = updateCompose {
        it.copy(attachments = it.attachments.filterIndexed { i, _ -> i != index })
    }

    fun addAttachment(uri: Uri) {
        val context = getApplication<Application>()
        val alreadyAttached = state.compose.attachments.sumOf { it.size }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    var name = "attachment"
                    var size = 0L
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIndex >= 0) cursor.getString(nameIndex)?.let { name = it }
                            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                        }
                    }
                    if (size > 20L * 1024 * 1024) throw SendFailure("Attachment exceeds 20 MiB")
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(64 * 1024)
                        var total = 0
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > 20 * 1024 * 1024) throw SendFailure("Attachment exceeds 20 MiB")
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    } ?: throw SendFailure("Cannot read the selected file")
                    if (alreadyAttached + bytes.size > 20L * 1024 * 1024) {
                        throw SendFailure("Combined attachments exceed 20 MiB")
                    }
                    val type = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    PendingAttachment(name = name, contentType = type, size = bytes.size.toLong(), bytes = bytes)
                }
            }
            result.onSuccess { file ->
                updateCompose {
                    it.copy(attachments = it.attachments + file, mms = true, error = "")
                }
            }.onFailure { failure ->
                updateCompose { it.copy(error = failure.message ?: "Cannot attach that file") }
            }
        }
    }

    fun send() {
        val compose = state.compose
        if (sending) return
        val typed = recipient(compose.number)
        val candidates = (compose.recipients + listOfNotNull(typed))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { phoneKey(it) }
        if (candidates.isEmpty()) {
            updateCompose { it.copy(error = "Add a recipient") }
            return
        }
        val numbers = mutableListOf<String>()
        for (candidate in candidates) {
            val number = recipient(candidate)
            if (number == null) {
                updateCompose { it.copy(error = "Include the country code, e.g. +12025550123") }
                return
            }
            numbers.add(number)
        }
        if (numbers.size > 10) {
            updateCompose { it.copy(error = "A group can have at most 10 recipients") }
            return
        }
        if (compose.text.isBlank() && compose.attachments.isEmpty()) {
            updateCompose { it.copy(error = "Write a message first") }
            return
        }
        sending = true
        updateCompose { it.copy(sending = true, error = "") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repo.send(numbers, compose.text, compose.subject, compose.attachments) }
            }
            sending = false
            result.onSuccess { sent ->
                val key = sent.conversationKey
                drafts.remove(key)
                drafts.remove("")
                numbers.forEach { drafts.remove(it) }
                requestThreadScroll(key)
                state = state.copy(
                    compose = if (sent.isGroup) {
                        ComposeState(recipients = sent.participants)
                    } else {
                        ComposeState(number = key, recipients = listOf(key))
                    },
                    screen = Screen.Thread(key),
                    currentNumber = key,
                )
                publish()
                notice(if (sent.isGroup) "Group message sent" else "Message sent")
                if (sent.isGroup) syncNow(full = false)
            }.onFailure {
                updateCompose { c -> c.copy(sending = false, error = it.message ?: "Send failed") }
            }
        }
    }

    fun saveAttachment(uri: Uri) {
        val attachment = state.attachment ?: return
        val path = attachment.path
        if (path == null) {
            notice("Attachment is not downloaded yet")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        File(path).inputStream().use { it.copyTo(out) }
                    } ?: throw SendFailure("Cannot write the selected file")
                }
            }
            result.onSuccess { notice("Attachment saved") }
                .onFailure { notice(it.message ?: "Save failed") }
        }
    }

    fun markOpen(path: String) {
        state = state.copy(openPath = path)
    }

    fun openedFile() {
        state = state.copy(openPath = null)
    }

    // ---- Accounts and settings ----

    fun selectAccount(id: String) {
        if (id == repo.config.activeAccount) return
        if (sending) {
            notice("Wait for the current send")
            return
        }
        val next = repo.config.copy(activeAccount = id)
        repo.replaceConfig(next)
        aliases = emptySet()
        state = state.copy(
            screen = Screen.Conversations, currentNumber = "", compose = ComposeState(),
            query = "", searching = false, lastSync = null, attachment = null,
        )
        drafts.clear()
        publish()
        startUpdates()
        syncNow(full = false)
    }

    fun saveAccount(
        id: String?,
        name: String,
        server: String,
        username: String,
        password: String,
    ): String? {
        if (sending && id == repo.config.activeAccount) return "Wait for the current send"
        val cleanedServer = server.trim().trimEnd('/')
        if (name.isBlank()) return "Account needs a name"
        val candidate = Account(
            id = id ?: repo.configStore.newAccount(name, cleanedServer, username).id,
            name = name.trim(),
            server = cleanedServer,
            username = username.trim(),
        )
        if (candidate.server.isBlank() || candidate.username.isBlank()) return "Server and username are required"
        val url = runCatching { java.net.URI(candidate.server) }.getOrNull()
        if (url?.host.isNullOrBlank() || (url?.scheme != "http" && url?.scheme != "https")) {
            return "Use an HTTP(S) server address"
        }
        val existingPassword = id?.let { repo.password(it) }
        if (password.isBlank() && existingPassword.isNullOrEmpty()) return "Password is required"
        val previous = repo.config
        val previousAccount = previous.accounts.firstOrNull { it.id == candidate.id }
        val connectionChanged = previousAccount == null ||
            previousAccount.server != candidate.server ||
            previousAccount.username != candidate.username ||
            password.isNotBlank()
        val accounts = previous.accounts.map { if (it.id == candidate.id) candidate else it } +
            (if (previous.accounts.none { it.id == candidate.id }) listOf(candidate) else emptyList())
        val active = previous.activeAccount.ifEmpty { candidate.id }
        val next = previous.copy(accounts = accounts, activeAccount = active)
        val error = next.validate()
        if (error != null) return error
        if (password.isNotBlank()) repo.storePassword(candidate.id, password)
        repo.replaceConfig(next)
        val activeChanged = previous.activeAccount != active
        if (candidate.id == active && (activeChanged || connectionChanged)) {
            if (!activeChanged) repo.reloadActive()
            startUpdates()
            syncNow(full = false)
        } else {
            publish()
        }
        return null
    }

    fun moveAccount(id: String, delta: Int) {
        val accounts = repo.config.accounts.toMutableList()
        val index = accounts.indexOfFirst { it.id == id }
        val target = index + delta
        if (index < 0 || target !in accounts.indices) return
        val item = accounts.removeAt(index)
        accounts.add(target, item)
        repo.replaceConfig(repo.config.copy(accounts = accounts))
        publish()
    }

    fun deleteAccount(id: String): String? {
        if (repo.config.accounts.size <= 1) return "Keep at least one account"
        if (sending) return "Wait for the current send"
        val wasActive = repo.config.activeAccount == id
        val accounts = repo.config.accounts.filterNot { it.id == id }
        val active = if (wasActive) accounts.first().id else repo.config.activeAccount
        repo.removePassword(id)
        repo.replaceConfig(repo.config.copy(accounts = accounts, activeAccount = active))
        state = state.copy(screen = Screen.Settings)
        if (wasActive) {
            startUpdates()
            syncNow(full = false)
        } else {
            publish()
        }
        return null
    }

    fun testAccount(account: Account, password: String, done: (String) -> Unit) {
        val effective = password.ifBlank { repo.password(account.id).orEmpty() }
        if (effective.isEmpty()) {
            done("Password is required")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { repo.checkConnection(account, effective) } }
            done(result.getOrElse { it.message ?: "Connection failed" })
        }
    }

    fun saveSettings(next: Config): String? {
        val error = next.validate()
        if (error != null) return error
        if (sending) return "Wait for the current send"
        if (next == repo.config) {
            state = state.copy(screen = Screen.Conversations)
            publish()
            return null
        }
        val previous = repo.config
        repo.replaceConfig(next)
        val connectionChanged = previous.timeoutSeconds != next.timeoutSeconds
        if (connectionChanged) repo.reloadActive()
        val loopsChanged = connectionChanged ||
            previous.reconcileSeconds != next.reconcileSeconds
        state = state.copy(screen = Screen.Conversations)
        if (loopsChanged) startUpdates()
        if (connectionChanged) syncNow(full = false)
        publish()
        return null
    }

    fun setTheme(theme: String) {
        val next = repo.config.copy(theme = theme)
        repo.replaceConfig(next)
        publish()
    }

    fun togglePagedScrolling() {
        repo.replaceConfig(repo.config.copy(pagedScrolling = !repo.config.pagedScrolling))
        publish()
    }

    fun onContactsPermissionChanged() {
        repo.contactBook.invalidateSystem()
        refreshContacts()
    }

    override fun onCleared() {
        updatesJob?.cancel()
        eventChannel?.close()
        repo.close()
        super.onCleared()
    }
}
