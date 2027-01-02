package com.gilgamesh.vibepakt

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun writeKclockConfig(settings: LockScreenSettings) {
    val content = "flux_path=${settings.fluxPath}\n" +
        "alert_time_seconds=${settings.alertSeconds}\n" +
        "alert_sound=${settings.alertSound}\n" +
        "alert_volume=${settings.alertVolume}\n"
    runCatching {
        RootShell.run(
            "printf '%s' ${RootShell.quote(content)} > /data/misc/kclock_config.tmp && " +
                "chmod 644 /data/misc/kclock_config.tmp && " +
                "mv /data/misc/kclock_config.tmp /data/misc/kclock_config",
            timeoutSeconds = 10,
        )
    }
}

@Composable
internal fun LockScreenSettingsSection() {
    val context = LocalContext.current
    val initial = remember { ConfigStore.loadLockScreen(context) }
    var fluxPath by rememberSaveable { mutableStateOf(initial.fluxPath) }
    var alertSeconds by rememberSaveable { mutableStateOf(initial.alertSeconds.toString()) }
    var alertSound by rememberSaveable { mutableStateOf(initial.alertSound) }
    var alertVolume by rememberSaveable { mutableStateOf(initial.alertVolume.toString()) }

    LaunchedEffect(fluxPath, alertSeconds, alertSound, alertVolume) {
        delay(350)
        val seconds = alertSeconds.trim().toIntOrNull()?.coerceIn(0, 86400)
            ?: DEFAULT_ALERT_SECONDS
        val volume = alertVolume.trim().toIntOrNull()?.coerceIn(0, 100)
            ?: DEFAULT_ALERT_VOLUME
        val settings = LockScreenSettings(fluxPath, seconds, alertSound, volume)
        ConfigStore.saveLockScreen(context, settings)
        withContext(Dispatchers.IO) { writeKclockConfig(settings) }
    }

    SectionHeader("Lock screen")
    Column(Modifier.padding(horizontal = ScreenPadding)) {
        FormField(
            value = fluxPath,
            onValueChange = { fluxPath = it },
            label = "Flux file",
            placeholder = DEFAULT_FLUX_PATH,
        )
        FormField(
            value = alertSeconds,
            onValueChange = { value ->
                if (value.all { it.isDigit() } && value.length <= 5) alertSeconds = value
            },
            label = "Alert time",
            placeholder = DEFAULT_ALERT_SECONDS.toString(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        FormField(
            value = alertSound,
            onValueChange = { alertSound = it },
            label = "Alert sound",
            placeholder = DEFAULT_ALERT_SOUND,
        )
        FormField(
            value = alertVolume,
            onValueChange = { value ->
                if (value.all { it.isDigit() } && value.length <= 3) alertVolume = value
            },
            label = "Alert volume",
            placeholder = DEFAULT_ALERT_VOLUME.toString(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}
