package com.gilgamesh.vibepakt

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val STATUS_TIME: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.systemDefault())

private fun hasSmsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECEIVE_SMS,
    ) == PackageManager.PERMISSION_GRANTED

private fun shortSmsError(error: String?): String =
    error.orEmpty().lineSequence().firstOrNull().orEmpty().take(80)

@Composable
internal fun SmsSettingsSection() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var storageGranted by remember { mutableStateOf(StorageAccess.hasAccess(context)) }
    var smsGranted by remember { mutableStateOf(hasSmsPermission(context)) }
    var last by remember { mutableStateOf(ConfigStore.lastStatus(context)) }
    var pending by remember { mutableIntStateOf(PendingStore.count(context)) }

    LaunchedEffect(refresh) {
        storageGranted = StorageAccess.hasAccess(context)
        smsGranted = hasSmsPermission(context)
        last = ConfigStore.lastStatus(context)
        pending = PendingStore.count(context)
    }

    val smsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> smsGranted = granted }
    val storageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { storageGranted = StorageAccess.hasAccess(context) }

    val initial = remember { ConfigStore.load(context) }
    var path by rememberSaveable { mutableStateOf(initial.maildirPath) }
    var senderDomain by rememberSaveable { mutableStateOf(initial.senderDomain) }
    var retryResult by remember { mutableStateOf<String?>(null) }
    var retryRunning by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) {
        retryResult = null
    }
    LaunchedEffect(path, senderDomain) {
        delay(350)
        ConfigStore.save(context, path, senderDomain)
    }

    fun retryPending() {
        if (retryRunning) return
        retryRunning = true
        retryResult = "Retrying\u2026"
        scope.launch {
            val result = withContext(Dispatchers.IO) { PendingStore.retry(context, path) }
            pending = PendingStore.count(context)
            if (pending == 0 && result.moved > 0 && last.result.startsWith("Pending")) {
                ConfigStore.recordLast(context, last.timeMs, "Stored")
                last = ConfigStore.lastStatus(context)
            }
            retryResult = when {
                result.error != null && result.moved == 0 ->
                    "Failed \u00b7 ${shortSmsError(result.error)}"
                result.error != null -> "Moved ${result.moved} \u00b7 ${result.remaining} left"
                result.moved > 0 && result.remaining == 0 -> "Moved ${result.moved}"
                result.moved > 0 -> "Moved ${result.moved} \u00b7 ${result.remaining} left"
                else -> "Nothing moved"
            }
            retryRunning = false
        }
    }

    SectionHeader("SMS to maildir")
    if (!storageGranted) {
        ValueRow(
            title = "Storage access",
            value = "Not granted",
            onClick = {
                if (StorageAccess.needsRuntimePermission()) {
                    storageLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_EXTERNAL_STORAGE,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE,
                        ),
                    )
                } else {
                    StorageAccess.openSystemSettings(context)
                }
            },
        )
    }
    if (!smsGranted) {
        ValueRow(
            title = "SMS permission",
            value = "Not granted",
            onClick = { smsLauncher.launch(Manifest.permission.RECEIVE_SMS) },
        )
    }
    Column(Modifier.padding(horizontal = ScreenPadding)) {
        FormField(
            value = path,
            onValueChange = { path = it },
            label = "Maildir directory",
            placeholder = "/storage/emulated/0/.../inbox.maildir",
        )
        FormField(
            value = senderDomain,
            onValueChange = { senderDomain = it },
            label = "Sender domain",
            placeholder = DEFAULT_SENDER_DOMAIN,
        )
    }
    ValueRow(
        title = "Last result",
        value = if (last.timeMs > 0) {
            "${STATUS_TIME.format(Instant.ofEpochMilli(last.timeMs))} \u00b7 ${last.result}"
        } else {
            "\u2014"
        },
    )
    if (pending > 0 || retryResult != null) {
        ValueRow(
            title = "Pending messages",
            value = pending.toString(),
        )
        ActionRow("Retry pending", retryResult, onAction = ::retryPending)
    }
}
