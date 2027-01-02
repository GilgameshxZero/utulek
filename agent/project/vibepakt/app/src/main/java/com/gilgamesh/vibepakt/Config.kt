package com.gilgamesh.vibepakt

import android.content.Context

const val DEFAULT_SENDER_DOMAIN = "sms.local"
const val DEFAULT_FLUX_PATH = "/storage/emulated/0/main.syncthing/canon/flux.md"
const val DEFAULT_ALERT_SECONDS = 60
const val DEFAULT_ALERT_SOUND =
    "/storage/emulated/0/main.syncthing/monochrome/sound/notification-cartoon_wink_magic_sparkle_511483.opus"
const val DEFAULT_ALERT_VOLUME = 100

data class AppSettings(
    val maildirPath: String = "",
    val senderDomain: String = DEFAULT_SENDER_DOMAIN,
)

data class LockScreenSettings(
    val fluxPath: String = DEFAULT_FLUX_PATH,
    val alertSeconds: Int = DEFAULT_ALERT_SECONDS,
    val alertSound: String = DEFAULT_ALERT_SOUND,
    val alertVolume: Int = DEFAULT_ALERT_VOLUME,
)

data class LastStatus(
    val timeMs: Long = 0L,
    val result: String = "",
)

object ConfigStore {
    private const val PREFS = "settings"
    private const val KEY_PATH = "maildir_path"
    private const val KEY_DOMAIN = "sender_domain"
    private const val KEY_LAST_TIME = "last_time"
    private const val KEY_LAST_RESULT = "last_result"
    private const val KEY_FLUX_PATH = "flux_path"
    private const val KEY_ALERT_SECONDS = "alert_time_seconds"
    private const val KEY_ALERT_SOUND = "alert_sound"
    private const val KEY_ALERT_VOLUME = "alert_volume"

    fun load(context: Context): AppSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AppSettings(
            maildirPath = prefs.getString(KEY_PATH, "").orEmpty(),
            senderDomain = prefs.getString(KEY_DOMAIN, DEFAULT_SENDER_DOMAIN).orEmpty(),
        )
    }

    fun save(context: Context, maildirPath: String, senderDomain: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PATH, maildirPath)
            .putString(KEY_DOMAIN, senderDomain)
            .apply()
    }

    fun loadLockScreen(context: Context): LockScreenSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return LockScreenSettings(
            fluxPath = prefs.getString(KEY_FLUX_PATH, DEFAULT_FLUX_PATH).orEmpty(),
            alertSeconds = prefs.getInt(KEY_ALERT_SECONDS, DEFAULT_ALERT_SECONDS),
            alertSound = prefs.getString(KEY_ALERT_SOUND, DEFAULT_ALERT_SOUND).orEmpty(),
            alertVolume = prefs.getInt(KEY_ALERT_VOLUME, DEFAULT_ALERT_VOLUME),
        )
    }

    fun saveLockScreen(context: Context, settings: LockScreenSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FLUX_PATH, settings.fluxPath)
            .putInt(KEY_ALERT_SECONDS, settings.alertSeconds)
            .putString(KEY_ALERT_SOUND, settings.alertSound)
            .putInt(KEY_ALERT_VOLUME, settings.alertVolume)
            .remove("ding_minutes")
            .remove("ding_sound")
            .apply()
    }

    fun recordLast(context: Context, timeMs: Long, result: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_TIME, timeMs)
            .putString(KEY_LAST_RESULT, result)
            .apply()
    }

    fun lastStatus(context: Context): LastStatus {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return LastStatus(
            timeMs = prefs.getLong(KEY_LAST_TIME, 0L),
            result = prefs.getString(KEY_LAST_RESULT, "").orEmpty(),
        )
    }
}
