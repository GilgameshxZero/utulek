package com.gilgamesh.sms2maildir

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val STATUS_TIME: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.systemDefault())

private fun hasSmsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECEIVE_SMS,
    ) == PackageManager.PERMISSION_GRANTED

private fun shortError(error: String?): String =
    error.orEmpty().lineSequence().firstOrNull().orEmpty().take(80)

@Composable
internal fun SettingsScreen() {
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

    var askedSms by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!smsGranted && !askedSms) {
            askedSms = true
            smsLauncher.launch(Manifest.permission.RECEIVE_SMS)
        }
    }

    val initial = remember { ConfigStore.load(context) }
    var path by rememberSaveable { mutableStateOf(initial.maildirPath) }
    var toAddress by rememberSaveable { mutableStateOf(initial.toAddress) }
    var senderDomain by rememberSaveable { mutableStateOf(initial.senderDomain) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testRunning by remember { mutableStateOf(false) }
    var retryResult by remember { mutableStateOf<String?>(null) }
    var retryRunning by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) {
        retryResult = null
    }

    fun testWrite() {
        if (testRunning) return
        testRunning = true
        testResult = "Testing\u2026"
        scope.launch {
            val result = withContext(Dispatchers.IO) { Maildir.testWrite(path) }
            testResult = if (result.ok) "OK" else "Failed \u00b7 ${shortError(result.error)}"
            testRunning = false
        }
    }

    fun retryPending() {
        if (retryRunning) return
        retryRunning = true
        retryResult = "Retrying\u2026"
        scope.launch {
            val result = withContext(Dispatchers.IO) { PendingStore.retry(context, path) }
            pending = PendingStore.count(context)
            if (pending == 0 && result.moved > 0 && last.result.startsWith("Pending")) {
                ConfigStore.recordLast(context, last.timeMs, last.sender, "Stored")
                last = ConfigStore.lastStatus(context)
            }
            retryResult = when {
                result.error != null && result.moved == 0 ->
                    "Failed \u00b7 ${shortError(result.error)}"
                result.error != null -> "Moved ${result.moved} \u00b7 ${result.remaining} left"
                result.moved > 0 && result.remaining == 0 -> "Moved ${result.moved}"
                result.moved > 0 -> "Moved ${result.moved} \u00b7 ${result.remaining} left"
                else -> "Nothing moved"
            }
            retryRunning = false
        }
    }

    Scaffold(topBar = { AppTopBar("sms2maildir") }) { padding ->
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState, enabled = false)
                .pagedScroll(scrollState),
        ) {
            SectionHeader("Storage")
            ValueRow(
                title = "Storage access",
                value = if (storageGranted) "Granted" else "Not granted",
                onClick = if (storageGranted) null else {
                    {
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
                    }
                },
            )
            if (!storageGranted) {
                NoteText("Allow storage access to write messages into the maildir.")
            }
            Column(Modifier.padding(horizontal = ScreenPadding)) {
                FormField(
                    value = path,
                    onValueChange = {
                        path = it
                        testResult = null
                        ConfigStore.setMaildirPath(context, it)
                    },
                    label = "Maildir directory",
                    placeholder = "/storage/emulated/0/.../inbox.maildir",
                )
            }
            ActionRow("Test write", testResult, ::testWrite)

            SectionHeader("Message")
            Column(Modifier.padding(horizontal = ScreenPadding)) {
                FormField(
                    value = toAddress,
                    onValueChange = {
                        toAddress = it
                        ConfigStore.setToAddress(context, it)
                    },
                    label = "To address",
                    placeholder = "sms2maildir@localhost",
                )
                FormField(
                    value = senderDomain,
                    onValueChange = {
                        senderDomain = it
                        ConfigStore.setSenderDomain(context, it)
                    },
                    label = "Sender domain",
                    placeholder = DEFAULT_SENDER_DOMAIN,
                )
            }

            SectionHeader("SMS")
            ValueRow(
                title = "SMS permission",
                value = if (smsGranted) "Granted" else "Not granted",
                onClick = if (smsGranted) null else {
                    { smsLauncher.launch(Manifest.permission.RECEIVE_SMS) }
                },
            )
            if (!smsGranted) {
                NoteText("Allow SMS permission to receive texts.")
            }
            ValueRow(
                title = "Last SMS",
                value = last.sender.ifBlank { "None" },
            )
            ValueRow(
                title = "Last result",
                value = if (last.timeMs > 0) {
                    "${STATUS_TIME.format(Instant.ofEpochMilli(last.timeMs))} \u00b7 ${last.result}"
                } else {
                    "\u2014"
                },
            )

            if (pending > 0 || retryResult != null) {
                SectionHeader("Queue")
                ValueRow(
                    title = "Pending messages",
                    value = pending.toString(),
                )
                ActionRow("Retry pending", retryResult, ::retryPending)
            }

            Text(
                "sms2maildir 0.1.1",
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 16.dp),
            )
        }
    }
}
