package com.gilgamesh.maildirt

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.FileObserver
import android.os.IBinder
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

data class OpenRequest(
    val folderId: String?,
    val folderRole: String?,
    val path: String,
)

object OpenRequests {
    var pending: OpenRequest? by mutableStateOf(null)
}

/** Live watcher state, read by Settings (same process as the service). */
object WatcherStatus {
    var active by mutableStateOf(false)
    var folderCount by mutableStateOf(0)
}

class MailNotificationService : Service() {
    private val failureHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "notification watcher task failed", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + failureHandler)
    private val observers = mutableListOf<FileObserver>()
    private var scanJob: Job? = null
    private var pollJob: Job? = null
    private val fileKeys = HashMap<String, String>()
    private val mimeReader by lazy { MimeReader(this) }
    private val seenCache = HashMap<String, MutableSet<String>>()
    private lateinit var prefs: android.content.SharedPreferences

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("notify", 0)
        createChannels()
        runCatching { startForeground(SERVICE_NOTIFICATION_ID, foregroundNotification()) }
            .onSuccess { WatcherStatus.active = true }
            .onFailure {
                Log.e(TAG, "could not start foreground watcher", it)
                stopSelf()
            }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scope.launch {
            runCatching {
                if (intent?.action == ACTION_SCAN) scanAll() else restartWatching()
            }.onFailure { Log.e(TAG, "could not start watching maildirs", it) }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopWatching()
        scope.cancel()
        WatcherStatus.active = false
        WatcherStatus.folderCount = 0
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Watch every maildir with "notify on new": announce a message when it
     * appears in new/ and withdraw the notification when it leaves.
     */
    private suspend fun restartWatching() {
        stopWatching()
        fileKeys.clear()
        seenCache.clear()
        val config = ConfigStore(this).load()
        val folders = config.folders.filter {
            it.notifyOnNew && File(it.path, "new").isDirectory
        }
        if (folders.isEmpty()) {
            WatcherStatus.folderCount = 0
            Log.d(TAG, "no maildir has notify on new")
            return
        }
        WatcherStatus.folderCount = folders.size

        val mask = FileObserver.CREATE or FileObserver.MOVED_TO or FileObserver.CLOSE_WRITE or
            FileObserver.DELETE or FileObserver.MOVED_FROM
        for (folder in folders) {
            for (sub in listOf("cur", "new")) {
                val dir = File(folder.path, sub)
                if (!dir.isDirectory) continue
                runCatching {
                    val observer = object : FileObserver(dir.absolutePath, mask) {
                        override fun onEvent(event: Int, path: String?) {
                            scanJob?.cancel()
                            scanJob = scope.launch {
                                delay(400)
                                runCatching { scanAll() }
                                    .onFailure { Log.w(TAG, "scan after file event failed", it) }
                            }
                        }
                    }
                    observer.startWatching()
                    observers.add(observer)
                }.onFailure { Log.e(TAG, "could not watch ${dir.absolutePath}", it) }
            }
        }

        Log.d(TAG, "watching ${folders.size} maildir(s), observers=${observers.size}")
        scanAll()

        // Observers can go stale silently on emulated storage (no events at all),
        // so a cheap directory-stamp watchdog always runs. It scans within
        // WATCHDOG_MS of a change even when no observer event ever arrives, and
        // still honours the configured check interval as a forced full scan.
        pollJob = scope.launch {
            watchdog(folders, config.notifyPollSeconds.coerceIn(30, 86_400))
        }
    }

    private fun folderStamp(folder: MaildirFolder): Long {
        var stamp = 17L
        for (sub in listOf("cur", "new")) {
            val dir = File(folder.path, sub)
            stamp = stamp * 31 + dir.lastModified()
            stamp = stamp * 31 + (dir.list()?.size ?: -1)
        }
        return stamp
    }

    private suspend fun CoroutineScope.watchdog(folders: List<MaildirFolder>, pollSeconds: Int) {
        val stamps = HashMap<String, Long>()
        for (folder in folders) stamps[folder.path] = folderStamp(folder)
        var lastForced = System.currentTimeMillis()
        while (isActive) {
            delay(WATCHDOG_MS)
            val now = System.currentTimeMillis()
            var changed = false
            for (folder in folders) {
                val stamp = folderStamp(folder)
                if (stamps[folder.path] != stamp) {
                    stamps[folder.path] = stamp
                    changed = true
                }
            }
            val forced = now - lastForced >= pollSeconds * 1000L
            if (changed || forced) {
                lastForced = now
                runCatching { scanAll() }
                    .onFailure { Log.w(TAG, "watchdog scan failed", it) }
                for (folder in folders) stamps[folder.path] = folderStamp(folder)
            }
        }
    }

    private fun stopWatching() {
        scanJob?.cancel()
        pollJob?.cancel()
        observers.forEach { runCatching { it.stopWatching() } }
        observers.clear()
    }

    /** Mark mail that predates the first run as already seen. */
    private fun ensureBaseline(config: AppConfig) {
        for (folder in config.folders) {
            if (!folder.notifyOnNew) continue
            val baselineKey = "baseline:${folder.path}"
            if (prefs.getBoolean(baselineKey, false)) continue
            val seen = loadSeen(folder.path)
            for (relativePath in messageFiles(folder)) {
                val key = notificationKey(File(folder.path, relativePath))
                if (key != null) seen.add(key)
            }
            saveSeen(folder.path, seen)
            prefs.edit().putBoolean(baselineKey, true).apply()
        }
    }

    private fun messageFiles(folder: MaildirFolder): List<String> {
        val result = ArrayList<String>()
        for (sub in listOf("cur", "new")) {
            val dir = File(folder.path, sub)
            dir.listFiles()?.forEach { file ->
                if (file.isFile && !file.name.startsWith(".")) result.add("$sub/${file.name}")
            }
        }
        return result
    }

    @Synchronized
    private fun scanAll() {
        val config = ConfigStore(this).load()
        ensureBaseline(config)
        val folders = config.folders.filter { it.notifyOnNew }
        val active = folders.mapTo(HashSet()) { it.path }
        // Withdraw anything still posted for a maildir that no longer notifies.
        for (entry in prefs.all.keys.filter { it.startsWith("posted:") }) {
            val path = entry.removePrefix("posted:")
            if (path in active) continue
            val posted = loadPosted(path)
            if (posted.isEmpty()) continue
            val manager = NotificationManagerCompat.from(this)
            posted.forEach { manager.cancel(notificationId(path, it)) }
            savePosted(path, emptySet())
        }
        for (folder in folders) scan(folder, config)
    }

    private fun baseName(name: String): String {
        val index = maxOf(name.lastIndexOf(":2,"), name.lastIndexOf(";2,"))
        return if (index > 0) name.substring(0, index) else name
    }

    private fun flagsOf(name: String): String {
        val index = maxOf(name.lastIndexOf(":2,"), name.lastIndexOf(";2,"))
        return if (index < 0) "" else name.substring(index + 3)
    }

    /** Read and draft files never notify; everything else in cur/ or new/ does. */
    private fun notifiable(file: File): Boolean {
        val flags = flagsOf(file.name)
        return 'S' !in flags && 'D' !in flags
    }

    @Synchronized
    private fun scan(folder: MaildirFolder, config: AppConfig) {
        val files = ArrayList<Pair<String, File>>()
        for (sub in listOf("cur", "new")) {
            File(folder.path, sub).listFiles()?.forEach { file ->
                if (file.isFile && !file.name.startsWith(".") && notifiable(file)) {
                    files.add("$sub/${file.name}" to file)
                }
            }
        }
        files.sortBy { it.first }

        val prefix = folder.path + "\u0000"
        val seen = seenCache.getOrPut(folder.path) { loadSeen(folder.path).toMutableSet() }
        val liveKeys = HashSet<String>()
        var seenChanged = false

        for ((relativePath, file) in files) {
            val cacheKey = prefix + baseName(file.name)
            val key = fileKeys[cacheKey]
                ?: notificationKey(file)?.also { fileKeys[cacheKey] = it }
                ?: continue
            liveKeys.add(key)
            if (key in seen) continue
            seen.add(key)
            seenChanged = true
            Log.d(TAG, "new message ${folder.path}/$relativePath")
            runCatching { postMessageNotification(folder, relativePath, key, config) }
                .onFailure { Log.w(TAG, "could not post for $relativePath", it) }
        }

        val liveBases = files.mapTo(HashSet()) { baseName(it.second.name) }
        fileKeys.keys.removeAll { it.startsWith(prefix) && it.removePrefix(prefix) !in liveBases }
        if (seenChanged) saveSeen(folder.path, seen.toList())

        val posted = loadPosted(folder.path)
        val stale = posted.filter { it !in liveKeys }
        if (stale.isNotEmpty()) {
            val manager = NotificationManagerCompat.from(this)
            for (key in stale) {
                manager.cancel(notificationId(folder.path, key))
                // Pre-0.6.5 builds used key.hashCode() as the notification id.
                manager.cancel(key.hashCode())
            }
            savePosted(folder.path, posted - stale.toSet())
            Log.d(TAG, "withdrew ${stale.size} notification(s) from ${folder.path}")
        }
    }

    private fun notificationId(folderPath: String, key: String): Int =
        (folderPath + "\u0000" + key).hashCode()

    private fun postMessageNotification(
        folder: MaildirFolder,
        relativePath: String,
        key: String,
        config: AppConfig,
    ) {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val file = File(folder.path, relativePath)
        val info = HeaderParser.info(file)
        val channel = if (config.notifySound) CHANNEL_SOUND else CHANNEL_QUIET

        val preview = if (config.notifyShowContent) {
            mimeReader.preview(file, 400)
        } else {
            ""
        }
        val title = if (config.notifyShowContent) {
            listOf(info.from, info.subject)
                .filter { it.isNotBlank() }
                .joinToString(" - ")
        } else {
            "New mail"
        }
        val text = if (config.notifyShowContent) {
            preview.ifBlank { info.subject }
        } else {
            "Open maildirt to read it"
        }
        val style = NotificationCompat.BigTextStyle().bigText(preview.ifBlank { text })

        val openIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("folderId", folder.id)
            putExtra("folderRole", folder.role.name)
            putExtra("path", relativePath)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val notificationId = notificationId(folder.path, key)
        val openPending = PendingIntent.getActivity(
            this,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(style)
            .setWhen(info.date)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .setCategory(NotificationCompat.CATEGORY_EMAIL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(
                if (config.notifySound) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT,
            )

        builder.addAction(
            R.drawable.ic_check,
            "Mark read",
            actionIntent(folder, relativePath, "read", notificationId),
        )
        if (config.folders.any { it.hasRole(FolderRole.ARCHIVE) }) {
            builder.addAction(
                R.drawable.ic_archive,
                "Archive",
                actionIntent(folder, relativePath, "archive", notificationId),
            )
        }

        runCatching {
            NotificationManagerCompat.from(this).notify(notificationId, builder.build())
        }.onSuccess {
            markPosted(folder, key)
            Log.d(TAG, "posted notification for $relativePath")
        }.onFailure {
            Log.w(TAG, "could not post notification for $relativePath", it)
        }
    }

    private fun actionIntent(
        folder: MaildirFolder,
        relativePath: String,
        operation: String,
        id: Int,
    ): PendingIntent {
        val intent = Intent(this, NotificationActionReceiver::class.java).apply {
            putExtra("folderId", folder.id)
            putExtra("path", relativePath)
            putExtra("op", operation)
            putExtra("notificationId", id)
        }
        return PendingIntent.getBroadcast(
            this,
            id + operation.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun notificationKey(file: File): String? {
        if (!file.isFile) return null
        val id = HeaderParser.messageId(file)
        if (!id.isNullOrBlank()) return id
        val base = file.name
        val cut = base.indexOfLast { it == ':' || it == ';' }
        return if (cut > 0) base.substring(0, cut) else base
    }

    /**
     * Seen keys were once stored as a StringSet; current builds store a newline-separated
     * String. Read either form and rewrite the legacy type so it cannot crash the process.
     */
    private fun loadSeen(folderPath: String): MutableList<String> {
        val key = "seen:$folderPath"
        val stored = runCatching { prefs.all[key] }.getOrNull() ?: return mutableListOf()
        val keys = LinkedHashSet<String>()
        when (stored) {
            is String -> keys.addAll(stored.split('\n').filter { it.isNotBlank() })
            is Set<*> -> {
                keys.addAll(stored.filterIsInstance<String>())
                runCatching { prefs.edit().putString(key, keys.joinToString("\n")).apply() }
                    .onFailure { Log.w(TAG, "could not migrate seen keys", it) }
            }
            else -> Log.w(TAG, "unexpected seen-key type ${stored.javaClass.name}")
        }
        return keys.toMutableList()
    }

    private fun saveSeen(folderPath: String, keys: Collection<String>) {
        val trimmed = if (keys.size > 5000) keys.toList().takeLast(5000) else keys.toList()
        seenCache[folderPath] = trimmed.toMutableSet()
        runCatching { prefs.edit().putString("seen:$folderPath", trimmed.joinToString("\n")).apply() }
            .onFailure { Log.w(TAG, "could not save seen keys", it) }
    }

    private fun loadPosted(folderPath: String): Set<String> =
        prefs.getString("posted:$folderPath", null)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()

    private fun savePosted(folderPath: String, keys: Set<String>) {
        runCatching { prefs.edit().putString("posted:$folderPath", keys.joinToString("\n")).apply() }
            .onFailure { Log.w(TAG, "could not save posted keys", it) }
    }

    private fun markPosted(folder: MaildirFolder, key: String) {
        val posted = loadPosted(folder.path)
        if (key !in posted) savePosted(folder.path, posted + key)
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        // Remove the channels older builds used for the foreground watcher.
        manager.deleteNotificationChannel("service")
        manager.deleteNotificationChannel("service_v2")
        // The foreground service needs a notification, but it lives on its own
        // channel: turning that channel off hides it while the watcher keeps
        // running, exactly like Syncthing's persistent channel.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SERVICE, "Background watcher", NotificationManager.IMPORTANCE_MIN)
                .apply {
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_SECRET
                },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SOUND, "New mail", NotificationManager.IMPORTANCE_HIGH),
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SILENT, "New mail (silent)", NotificationManager.IMPORTANCE_LOW),
        )
        // Quiet but still visible in third-party drawers: default importance, no sound.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_QUIET, "New mail (quiet)", NotificationManager.IMPORTANCE_DEFAULT)
                .apply {
                    setSound(null, null)
                    enableVibration(false)
                },
        )
    }

    private fun foregroundNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("maildirt")
            .setContentText("Watching for new mail")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val TAG = "MailNotify"
        const val CHANNEL_SERVICE = "watcher"
        const val CHANNEL_SOUND = "mail_sound"
        const val CHANNEL_SILENT = "mail_silent"
        const val CHANNEL_QUIET = "mail_quiet_v2"
        const val SERVICE_NOTIFICATION_ID = 1
        private const val ACTION_SCAN = "com.gilgamesh.maildirt.SCAN"
        private const val WATCHDOG_MS = 30_000L

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, MailNotificationService::class.java),
                )
            }
        }

        /** Post anything that arrived while the app was foreground. */
        fun scanNow(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, MailNotificationService::class.java).setAction(ACTION_SCAN),
                )
            }
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val folderId = intent.getStringExtra("folderId") ?: return
        val path = intent.getStringExtra("path") ?: return
        val operation = intent.getStringExtra("op") ?: return
        val notificationId = intent.getIntExtra("notificationId", 0)

        runCatching {
            val config = ConfigStore(context).load()
            val folder = config.folders.firstOrNull { it.id == folderId } ?: return
            val source = MaildirFolderStore(folder)
            val entry = source.entry(path) ?: return

            when (operation) {
                "read" -> source.setSeen(entry, true)
                "archive" -> {
                    val archive = config.folders.firstOrNull { it.hasRole(FolderRole.ARCHIVE) }
                    if (archive != null) {
                        source.moveTo(MaildirFolderStore(archive), entry, addSeen = true)
                    }
                }
            }
            NotificationManagerCompat.from(context).cancel(notificationId)
        }.onFailure {
            Log.w("MailNotify", "notification action $operation failed", it)
        }
    }
}

/** Restart the inbox watcher after a reboot or an app update. */
class MailNotificationBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> MailNotificationService.start(context)
        }
    }
}
