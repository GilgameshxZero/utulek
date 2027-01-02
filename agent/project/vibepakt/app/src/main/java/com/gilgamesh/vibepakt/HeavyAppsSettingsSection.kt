package com.gilgamesh.vibepakt

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

internal const val HEAVY_APPS_SETTING = "heavy_apps"
internal const val HEAVY_APPS_DELAY_SETTING = "heavy_apps_delay_s"
internal const val HEAVY_APPS_DEFAULT_DELAY = 60

data class HeavyAppEntry(
    val pkg: String,
    val keepPush: Boolean,
)

private val DEFAULT_HEAVY_APPS = listOf(
    "com.android.vending" to false,
    "com.tencent.mm" to true,
    "com.discord" to true,
    "com.facebook.orca" to true,
    "com.ubercab" to true,
    "me.lyft.android" to true,
    "co.hinge.app" to true,
    "org.mozilla.fennec_fdroid" to true,
)

private fun parseHeavyApps(raw: String?): List<HeavyAppEntry> {
    if (raw == null || raw.isEmpty()) return emptyList()
    val result = ArrayList<HeavyAppEntry>()
    for (rawLine in raw.split("\n")) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        val sep = line.lastIndexOf('|')
        val pkg: String
        val keepPush: Boolean
        if (sep > 0) {
            pkg = line.substring(0, sep).trim()
            keepPush = line.substring(sep + 1).trim() == "1"
        } else {
            pkg = line
            keepPush = true
        }
        if (pkg.isNotEmpty() && result.none { it.pkg == pkg }) {
            result.add(HeavyAppEntry(pkg, keepPush))
        }
    }
    return result
}

internal fun serializeHeavyApps(entries: List<HeavyAppEntry>): String =
    entries.joinToString("\n") { "${it.pkg}|${if (it.keepPush) 1 else 0}" }

private fun writeHeavyAppsRaw(context: Context, entries: List<HeavyAppEntry>) {
    try {
        Settings.Global.putString(
            context.contentResolver,
            HEAVY_APPS_SETTING,
            serializeHeavyApps(entries),
        )
    } catch (_: Throwable) {
    }
}

internal fun writeHeavyApps(context: Context, entries: List<HeavyAppEntry>) {
    writeHeavyAppsRaw(context, entries)
}

internal fun launcherApps(context: Context): List<Pair<String, String>> {
    val pm = context.packageManager
    val labels = LinkedHashMap<String, String>()
    try {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        for (info in resolved) {
            val activity = info.activityInfo ?: continue
            val pkg = activity.packageName ?: continue
            if (labels.containsKey(pkg)) continue
            val label = runCatching { info.loadLabel(pm).toString() }.getOrNull()
                .orEmpty().trim().ifEmpty { pkg }
            labels[pkg] = label
        }
    } catch (_: Throwable) {
    }
    return labels.entries
        .map { it.key to it.value }
        .sortedBy { it.second.lowercase() }
}

private fun launcherLabels(context: Context): Map<String, String> {
    val map = HashMap<String, String>()
    for ((pkg, label) in launcherApps(context)) map[pkg] = label
    return map
}

internal fun readHeavyApps(context: Context): List<HeavyAppEntry> {
    val raw = try {
        Settings.Global.getString(context.contentResolver, HEAVY_APPS_SETTING)
    } catch (_: Throwable) {
        null
    }
    if (raw != null) return parseHeavyApps(raw)
    val visible = launcherLabels(context).keys
    val seeded = DEFAULT_HEAVY_APPS.mapNotNull { (pkg, keepPush) ->
        if (pkg in visible) HeavyAppEntry(pkg, keepPush) else null
    }
    writeHeavyAppsRaw(context, seeded)
    return seeded
}

internal fun readHeavyDelaySeconds(context: Context): Int {
    val value = readGlobalInt(context, HEAVY_APPS_DELAY_SETTING, HEAVY_APPS_DEFAULT_DELAY)
    return if (value in 5..3600) value else HEAVY_APPS_DEFAULT_DELAY
}

@Composable
internal fun HeavyAppsSettingsSection(
    entries: List<HeavyAppEntry>,
    delaySeconds: Int,
    onToggle: (String) -> Unit,
    onRemove: (String) -> Unit,
    onAdd: () -> Unit,
    onDelayChange: (Int) -> Unit,
) {
    val context = LocalContext.current
    val labels = remember { launcherLabels(context) }
    var delayText by rememberSaveable { mutableStateOf(delaySeconds.toString()) }
    LaunchedEffect(delayText) {
        delay(350)
        val seconds = delayText.trim().toIntOrNull()?.coerceIn(5, 3600)
            ?: HEAVY_APPS_DEFAULT_DELAY
        onDelayChange(seconds)
    }
    SectionHeader("Heavy apps", addLabel = "+", onAdd = onAdd)
    Column(Modifier.padding(horizontal = ScreenPadding)) {
        FormField(
            value = delayText,
            onValueChange = { value ->
                if (value.all { it.isDigit() } && value.length <= 5) delayText = value
            },
            label = "Delay",
            placeholder = HEAVY_APPS_DEFAULT_DELAY.toString(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
    for (entry in entries) {
        val label = labels[entry.pkg] ?: entry.pkg
        HeavyAppRow(
            title = label,
            value = if (entry.keepPush) "Kill main" else "Force stop",
            onClick = { onToggle(entry.pkg) },
            onRemove = { onRemove(entry.pkg) },
        )
    }
}

@Composable
internal fun HeavyAppsAddScreen(
    excluded: Set<String>,
    onAdd: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val apps = remember { launcherApps(context) }
    val available = apps.filter { it.first !in excluded && it.first != context.packageName }
    BackHandler { onBack() }
    Scaffold(
        topBar = { AppTopBar(title = "Add app", onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState, enabled = false)
                .pagedScroll(scrollState),
        ) {
            for ((pkg, label) in available) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAdd(pkg) }
                        .padding(horizontal = ScreenPadding, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
