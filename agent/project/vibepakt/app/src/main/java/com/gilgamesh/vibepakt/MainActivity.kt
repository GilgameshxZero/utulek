package com.gilgamesh.vibepakt

import android.content.Context
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SETTING_SIDE_MODE = "sidesw_mode"
private const val STOCK_ID = "default"

private enum class Toggle(val key: String, val default: Int) {
    WalletChime("wallet_chime_muted", 1),
    WakeOnPlug("plug_wake_enabled", 0),
    CameraFix("camera_compat", 1),
}

internal fun readGlobalInt(context: Context, key: String, default: Int): Int =
    try {
        Settings.Global.getInt(context.contentResolver, key, default)
    } catch (_: Throwable) {
        default
    }

internal fun writeGlobalInt(context: Context, key: String, value: Int) {
    try {
        Settings.Global.putInt(context.contentResolver, key, value)
    } catch (_: Throwable) {
    }
}

internal fun readSideMode(context: Context): Int =
    if (readGlobalInt(context, SETTING_SIDE_MODE, 0) != 0) 1 else 0

private fun writeSideMode(context: Context, mode: Int) {
    writeGlobalInt(context, SETTING_SIDE_MODE, mode)
}

private fun shortError(error: String?): String =
    error.orEmpty().lineSequence().firstOrNull()?.trim().orEmpty().take(120)

private fun normalizeHex(value: String): String =
    value.trim().replace(":", "").replace(" ", "").replace("-", "").uppercase()

private fun formatKeybox(expiresAt: Long?, error: String?): String {
    if (!error.isNullOrBlank()) return "Invalid"
    if (expiresAt == null) return "Unknown"
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val date = format.format(Date(expiresAt))
    val days = (expiresAt - System.currentTimeMillis()) / 86400000L
    return when {
        days < 0 -> "$date (expired)"
        days == 0L -> "$date (<1d)"
        else -> "$date (${days}d)"
    }
}

@Composable
private fun MainScreen(
    sideMode: Int,
    flags: Map<Toggle, Boolean>,
    state: ProfileState?,
    loading: Boolean,
    loadError: String?,
    switching: Boolean,
    actionError: Pair<String, String>?,
    integrity: IntegrityState?,
    integrityError: String?,
    refreshing: Boolean,
    heavyApps: List<HeavyAppEntry>,
    heavyDelay: Int,
    onMode: (Int) -> Unit,
    onToggle: (Toggle) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onActivate: (String) -> Unit,
    onRemoveProfile: (String) -> Unit,
    onToggleHeavy: (String) -> Unit,
    onRemoveHeavy: (String) -> Unit,
    onAddHeavy: () -> Unit,
    onHeavyDelay: (Int) -> Unit,
) {
    val scrollState = rememberScrollState()
    Scaffold(
        topBar = {
            AppTopBar(title = "vibepakt")
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState, enabled = false)
                .pagedScroll(scrollState),
        ) {
            SectionHeader("Side switch")
            CheckRow("Offline+", checked = sideMode == 0) { onMode(0) }
            CheckRow("Do not disturb", checked = sideMode == 1) { onMode(1) }

            SectionHeader("Google Wallet")
            ValueRow(
                "Tap sound",
                if (flags[Toggle.WalletChime] == true) "Muted" else "Sound",
            ) { onToggle(Toggle.WalletChime) }

            SectionHeader("Power")
            ValueRow(
                "Wake on plug",
                if (flags[Toggle.WakeOnPlug] == true) "On" else "Off",
            ) { onToggle(Toggle.WakeOnPlug) }

            val integ = integrity
            SectionHeader("Battery")
            ValueRow(
                "Doze",
                if (integ?.dozeLight != null && integ.dozeDeep != null) {
                    "light ${integ.dozeLight} \u00b7 deep ${integ.dozeDeep}"
                } else {
                    "Unknown"
                },
            )
            ValueRow(
                "Battery",
                if (integ?.offRate != null && integ.onRate != null) {
                    "off ${integ.offRate} \u00b7 on ${integ.onRate}"
                } else {
                    "Unknown"
                },
            )

            LockScreenSettingsSection()

            SectionHeader("Camera")
            ValueRow(
                "Compatibility",
                if (flags[Toggle.CameraFix] == true) "On" else "Off",
            ) { onToggle(Toggle.CameraFix) }

            val nfcStatus = when {
                loading && state == null -> "Loading\u2026"
                switching -> "Switching\u2026"
                else -> null
            }
            SectionHeader(
                "NFC card",
                trailing = nfcStatus,
                addLabel = "+",
                onAdd = onAdd,
            )
            when {
                loadError != null -> {
                    StatusNote("Root unavailable", loadError)
                    ActionRow("Retry", null, enabled = true, onAction = onRetry)
                }
                state != null -> {
                    if (actionError != null) {
                        ErrorLine(actionError.first, actionError.second)
                    }
                    CheckRow(
                        "Stock",
                        checked = state.activeId == STOCK_ID,
                        enabled = !switching,
                    ) { onActivate(STOCK_ID) }
                    for (profile in state.profiles) {
                        val active = state.activeId == profile.id || state.activeId == profile.name
                        CheckRow(
                            profile.name,
                            checked = active,
                            enabled = !switching,
                            onRemove = { onRemoveProfile(profile.id) },
                        ) { onActivate(profile.id) }
                    }
                }
            }

            SmsSettingsSection()

            SectionHeader("Integrity")
            ValueRow(
                "Device integrity",
                if (refreshing) "Waiting..." else integ?.deviceVerdict ?: "Unknown",
            )
            ValueRow(
                "Auto-refresh",
                if (refreshing) {
                    "Refreshing..."
                } else {
                    when (integ?.result) {
                        "OK" -> "OK"
                        "FAIL" -> "Failed"
                        else -> "Unknown"
                    }
                },
            ) { onRefresh() }
            ValueRow("Last run", integ?.lastRun ?: "Unknown")
            ValueRow(
                "Keybox",
                formatKeybox(integ?.keyboxExpiresAt, integ?.keyboxError),
            )
            if (integ?.result == "FAIL" && !integ.reason.isNullOrBlank()) {
                ErrorLine("Auto-refresh", integ.reason)
            }
            if (!integ?.deviceError.isNullOrBlank()) {
                ErrorLine("Integrity", integ.deviceError)
            }
            if (integ?.keyboxError != null) {
                ErrorLine("Keybox", integ.keyboxError)
            }
            if (integrityError != null) {
                ErrorLine("Auto-refresh", integrityError)
            }

            val mounts = integ?.mounts.orEmpty()
            val mountedCount = mounts.values.count { it }
            val mountSummary = when {
                mounts.isEmpty() -> "Unknown"
                mountedCount == mounts.size -> "$mountedCount/${mounts.size}"
                else -> "$mountedCount/${mounts.size}: " + mounts.filterValues { !it }.keys.joinToString(", ")
            }
            SectionHeader("Mounts", trailing = mountSummary)

            HeavyAppsSettingsSection(
                entries = heavyApps,
                delaySeconds = heavyDelay,
                onToggle = onToggleHeavy,
                onRemove = onRemoveHeavy,
                onAdd = onAddHeavy,
                onDelayChange = onHeavyDelay,
            )

            Text(
                "vibepakt 1.0",
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun AddProfileScreen(
    name: String,
    onNameChange: (String) -> Unit,
    uid: String,
    onUidChange: (String) -> Unit,
    atqa: String,
    onAtqaChange: (String) -> Unit,
    sak: String,
    onSakChange: (String) -> Unit,
    saving: Boolean,
    error: Pair<String, String>?,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    val scrollState = rememberScrollState()
    BackHandler(enabled = !saving) { onBack() }
    Scaffold(
        topBar = {
            AppTopBar(title = "Add profile", onBack = if (saving) null else onBack)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState, enabled = false)
                .pagedScroll(scrollState),
        ) {
            Column(Modifier.padding(horizontal = ScreenPadding)) {
                FormField(
                    value = name,
                    onValueChange = onNameChange,
                    label = "Name",
                    placeholder = "Office badge",
                )
                FormField(
                    value = uid,
                    onValueChange = onUidChange,
                    label = "UID",
                    placeholder = "Hex, 4/7/10 bytes",
                )
                FormField(
                    value = atqa,
                    onValueChange = onAtqaChange,
                    label = "ATQA",
                    placeholder = "0400",
                )
                FormField(
                    value = sak,
                    onValueChange = onSakChange,
                    label = "SAK",
                    placeholder = "28",
                )
            }
            if (error != null) {
                ErrorLine(error.first, error.second)
            }
            ActionRow(
                label = "Add profile",
                result = if (saving) "Adding\u2026" else null,
                enabled = !saving,
                onAction = onSave,
            )
        }
    }
}

@Composable
private fun VibepaktApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var screen by rememberSaveable { mutableStateOf("main") }
    var sideMode by remember { mutableIntStateOf(readSideMode(context)) }
    val flags = remember {
        mutableStateMapOf<Toggle, Boolean>().apply {
            for (toggle in Toggle.entries) {
                put(toggle, readGlobalInt(context, toggle.key, toggle.default) != 0)
            }
        }
    }
    var heavyApps by remember { mutableStateOf(readHeavyApps(context)) }
    var heavyDelay by remember { mutableIntStateOf(readHeavyDelaySeconds(context)) }

    var state by remember { mutableStateOf<ProfileState?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var switching by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<Pair<String, String>?>(null) }
    var integrity by remember { mutableStateOf<IntegrityState?>(null) }
    var integrityError by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }

    var name by rememberSaveable { mutableStateOf("") }
    var uid by rememberSaveable { mutableStateOf("") }
    var atqa by rememberSaveable { mutableStateOf("0400") }
    var sak by rememberSaveable { mutableStateOf("28") }
    var saving by remember { mutableStateOf(false) }
    var addError by remember { mutableStateOf<Pair<String, String>?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                sideMode = readSideMode(context)
                for (toggle in Toggle.entries) {
                    flags[toggle] = readGlobalInt(context, toggle.key, toggle.default) != 0
                }
                heavyApps = readHeavyApps(context)
                heavyDelay = readHeavyDelaySeconds(context)
                refresh++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refresh) {
        loading = true
        val cardJob = async(Dispatchers.IO) {
            runCatching {
                val first = CardCtl.loadState()
                val prefs = context.getSharedPreferences("vibepakt", Context.MODE_PRIVATE)
                val seeded = prefs.getBoolean("seeded", false)
                if (!seeded) {
                    val updated = if (CardCtl.ensureWeWork(first)) CardCtl.loadState() else first
                    prefs.edit().putBoolean("seeded", true).apply()
                    updated
                } else {
                    first
                }
            }
        }
        val integrityJob = async(Dispatchers.IO) {
            runCatching { Integrity.load(context.filesDir) }
        }
        cardJob.await()
            .onSuccess {
                state = it
                loadError = null
            }
            .onFailure { loadError = shortError(it.message) }
        loading = false
        integrityJob.await()
            .onSuccess {
                integrity = it
                integrityError = null
            }
            .onFailure { integrityError = shortError(it.message) }
    }

    fun openAddScreen() {
        name = ""
        uid = ""
        atqa = "0400"
        sak = "28"
        addError = null
        saving = false
        screen = "add"
    }

    fun activate(id: String) {
        if (switching) return
        switching = true
        actionError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CardCtl.useProfile(id) }
            }
            if (result.isSuccess) {
                withContext(Dispatchers.IO) {
                    runCatching { CardCtl.loadState() }
                }.onSuccess { state = it }
            } else {
                actionError = "Switch failed" to shortError(result.exceptionOrNull()?.message)
            }
            switching = false
        }
    }

    fun removeProfile(id: String) {
        if (switching) return
        switching = true
        actionError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CardCtl.removeProfile(id) }
            }
            if (result.isSuccess) {
                withContext(Dispatchers.IO) {
                    runCatching { CardCtl.loadState() }
                }.onSuccess {
                    state = it
                    loadError = null
                }.onFailure {
                    loadError = shortError(it.message)
                }
            } else {
                actionError = "Remove failed" to shortError(result.exceptionOrNull()?.message)
            }
            switching = false
        }
    }

    fun saveProfile() {
        if (saving) return
        val n = name.trim()
        val u = normalizeHex(uid)
        val a = normalizeHex(atqa)
        val s = normalizeHex(sak)
        val validation = when {
            n.isEmpty() -> "Enter a profile name."
            !Regex("[A-Za-z0-9._-]+").matches(n) -> "Name: letters, digits, . _ -"
            u.isEmpty() -> "UID: enter hex."
            !Regex("[0-9A-F]+").matches(u) -> "UID: hex only."
            u.length !in setOf(8, 14, 20) -> "UID: 4, 7, or 10 bytes."
            !Regex("[0-9A-F]+").matches(a) || a.length != 4 -> "ATQA: 4 hex digits."
            !Regex("[0-9A-F]+").matches(s) || s.length != 2 -> "SAK: 2 hex digits."
            else -> null
        }
        if (validation != null) {
            addError = "Not added" to validation
            return
        }
        saving = true
        addError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CardCtl.addProfile(n, u, a, s) }
            }
            if (result.isSuccess) {
                saving = false
                screen = "main"
                refresh++
            } else {
                addError = "Not added" to shortError(result.exceptionOrNull()?.message)
                saving = false
            }
        }
    }

    fun refreshIntegrity() {
        if (refreshing) return
        refreshing = true
        integrityError = null
        scope.launch {
            val triggerError = withContext(Dispatchers.IO) {
                runCatching {
                    RootShell.run(
                        "sh /data/adb/service.d/99-integrity-autorefresh.sh trigger",
                        timeoutSeconds = 200,
                    )
                }.exceptionOrNull()?.message?.let { shortError(it) }
            }
            val reload = withContext(Dispatchers.IO) {
                runCatching { Integrity.load(context.filesDir) }
            }
            reload.onSuccess {
                integrity = it
                if (triggerError != null) integrityError = triggerError
            }.onFailure {
                integrityError = shortError(it.message) ?: triggerError
            }
            refreshing = false
        }
    }

    fun updateHeavyApps(updated: List<HeavyAppEntry>) {
        heavyApps = updated
        writeHeavyApps(context, updated)
    }

    fun updateHeavyDelay(seconds: Int) {
        val clamped = seconds.coerceIn(5, 3600)
        heavyDelay = clamped
        writeGlobalInt(context, HEAVY_APPS_DELAY_SETTING, clamped)
    }

    VibepaktTheme {
        if (screen == "heavy_add") {
            HeavyAppsAddScreen(
                excluded = heavyApps.map { it.pkg }.toSet(),
                onAdd = { pkg ->
                    if (heavyApps.none { it.pkg == pkg }) {
                        updateHeavyApps(heavyApps + HeavyAppEntry(pkg, true))
                    }
                },
                onBack = { screen = "main" },
            )
        } else if (screen == "add") {
            AddProfileScreen(
                name = name,
                onNameChange = { name = it; addError = null },
                uid = uid,
                onUidChange = { uid = it; addError = null },
                atqa = atqa,
                onAtqaChange = { atqa = it; addError = null },
                sak = sak,
                onSakChange = { sak = it; addError = null },
                saving = saving,
                error = addError,
                onBack = { screen = "main" },
                onSave = ::saveProfile,
            )
        } else {
            MainScreen(
                sideMode = sideMode,
                flags = flags,
                state = state,
                loading = loading,
                loadError = loadError,
                switching = switching,
                actionError = actionError,
                integrity = integrity,
                integrityError = integrityError,
                refreshing = refreshing,
                heavyApps = heavyApps,
                heavyDelay = heavyDelay,
                onMode = { mode ->
                    writeSideMode(context, mode)
                    sideMode = mode
                },
                onRefresh = ::refreshIntegrity,
                onToggle = { toggle ->
                    val next = !(flags[toggle] ?: (toggle.default != 0))
                    writeGlobalInt(context, toggle.key, if (next) 1 else 0)
                    flags[toggle] = next
                },
                onRetry = {
                    loadError = null
                    refresh++
                },
                onAdd = ::openAddScreen,
                onActivate = { id -> activate(id) },
                onRemoveProfile = ::removeProfile,
                onToggleHeavy = { pkg ->
                    updateHeavyApps(
                        heavyApps.map {
                            if (it.pkg == pkg) it.copy(keepPush = !it.keepPush) else it
                        },
                    )
                },
                onRemoveHeavy = { pkg ->
                    updateHeavyApps(heavyApps.filterNot { it.pkg == pkg })
                },
                onAddHeavy = { screen = "heavy_add" },
                onHeavyDelay = ::updateHeavyDelay,
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VibepaktApp() }
    }
}
