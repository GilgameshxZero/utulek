package com.gilgamesh.vibepakt

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class DingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DING) return
        val path = intent.getStringExtra(EXTRA_PATH).orEmpty().trim()
        if (path.isEmpty()) return
        val file = File(path)
        if (!file.isFile) return
        val volume = intent.getIntExtra(EXTRA_VOLUME, DEFAULT_ALERT_VOLUME).coerceIn(0, 100) / 100f
        val gain = volume * volume * volume
        vibrateAlert(context)

        val pending = goAsync()
        val done = AtomicBoolean(false)
        val handler = Handler(Looper.getMainLooper())
        var player: MediaPlayer? = null

        fun finish() {
            if (done.compareAndSet(false, true)) pending.finish()
        }

        val timeout = Runnable {
            runCatching { player?.release() }
            player = null
            finish()
        }
        handler.postDelayed(timeout, 10000L)

        Thread({
            try {
                val mp = MediaPlayer()
                player = mp
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                mp.setDataSource(file.absolutePath)
                mp.setOnCompletionListener {
                    handler.removeCallbacks(timeout)
                    runCatching { mp.release() }
                    player = null
                    finish()
                }
                mp.setOnErrorListener { _, _, _ ->
                    handler.removeCallbacks(timeout)
                    runCatching { mp.release() }
                    player = null
                    finish()
                    true
                }
                mp.prepare()
                val speaker = (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
                    ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                    ?.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                if (speaker != null) mp.setPreferredDevice(speaker)
                mp.setVolume(gain, gain)
                mp.start()
            } catch (_: Throwable) {
                handler.removeCallbacks(timeout)
                runCatching { player?.release() }
                player = null
                finish()
            }
        }, "vibepakt-ding").start()
    }

    private fun vibrateAlert(context: Context) {
        try {
            val vibrator = context.getSystemService(Vibrator::class.java) ?: return
            if (vibrator.hasVibrator()) {
                val effect = VibrationEffect.createOneShot(
                    ALERT_VIBRATE_MS,
                    VibrationEffect.DEFAULT_AMPLITUDE,
                )
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                vibrator.vibrate(effect, attrs)
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        const val ACTION_DING = "com.gilgamesh.vibepakt.DING"
        const val EXTRA_PATH = "path"
        const val EXTRA_VOLUME = "volume"
        private const val ALERT_VIBRATE_MS = 1000L
    }
}
