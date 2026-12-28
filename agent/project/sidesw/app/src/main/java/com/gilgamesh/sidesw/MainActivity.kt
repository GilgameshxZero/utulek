package com.gilgamesh.sidesw

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

internal const val PREFS = "sidesw"
internal const val KEY_SIDE_MODE = "mode"
internal const val ACTION_MODE = "com.gilgamesh.sidesw.MODE"
internal const val EXTRA_MODE = "mode"
internal const val KEY_WALLET_CHIME = "wallet_chime_muted"

internal fun readMode(context: Context): Int =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_SIDE_MODE, 0)

internal fun sendMode(context: Context, mode: Int) {
    context.sendBroadcast(Intent(ACTION_MODE).putExtra(EXTRA_MODE, mode))
}

internal fun readWalletChimeMuted(context: Context): Boolean =
    Settings.Global.getInt(context.contentResolver, KEY_WALLET_CHIME, 1) != 0

internal fun writeWalletChimeMuted(context: Context, muted: Boolean) {
    try {
        Settings.Global.putInt(
            context.contentResolver,
            KEY_WALLET_CHIME,
            if (muted) 1 else 0,
        )
    } catch (_: SecurityException) {
    }
}

@Composable
private fun SideSwitchScreen(
    mode: Int,
    chimeMuted: Boolean,
    onSelect: (Int) -> Unit,
    onToggleChime: () -> Unit,
) {
    val scrollState = rememberScrollState()
    Scaffold(topBar = { AppTopBar("sidesw") }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState, enabled = false)
                .pagedScroll(scrollState),
        ) {
            SectionHeader("Side switch action")
            CompoundRow(
                title = "Offline+",
                subtitle = "Stock behavior: radios off, airplane mode",
                trailing = if (mode == 0) "\u2713" else null,
                onClick = { onSelect(0) },
            )
            CompoundRow(
                title = "Silent mode",
                subtitle = "Toggle ringtone silent",
                trailing = if (mode == 1) "\u2713" else null,
                onClick = { onSelect(1) },
            )
            CompoundRow(
                title = "Do not disturb",
                subtitle = "Toggle total silence",
                trailing = if (mode == 2) "\u2713" else null,
                onClick = { onSelect(2) },
            )
            NoteText("Move the side switch down for the selected action, up to restore.")
            SectionHeader("Google Wallet")
            CompoundRow(
                title = "Mute tap sound",
                subtitle = "Silence payment chime",
                trailing = if (chimeMuted) "\u2713" else null,
                onClick = onToggleChime,
            )
            Text(
                "sidesw 0.2",
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 16.dp),
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            var mode by remember { mutableIntStateOf(readMode(context)) }
            var chimeMuted by remember { mutableStateOf(readWalletChimeMuted(context)) }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        mode = readMode(context)
                        chimeMuted = readWalletChimeMuted(context)
                        sendMode(context, mode)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            SideswTheme {
                SideSwitchScreen(
                    mode = mode,
                    chimeMuted = chimeMuted,
                    onSelect = { selected ->
                        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                            .edit().putInt(KEY_SIDE_MODE, selected).apply()
                        mode = selected
                        sendMode(context, selected)
                    },
                    onToggleChime = {
                        val next = !chimeMuted
                        writeWalletChimeMuted(context, next)
                        chimeMuted = readWalletChimeMuted(context)
                    },
                )
            }
        }
    }
}
