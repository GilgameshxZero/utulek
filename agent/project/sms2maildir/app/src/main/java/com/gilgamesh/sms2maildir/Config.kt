package com.gilgamesh.sms2maildir

import android.content.Context

const val DEFAULT_SENDER_DOMAIN = "sms.local"

data class AppSettings(
    val maildirPath: String = "",
    val toAddress: String = "sms2maildir@localhost",
    val senderDomain: String = DEFAULT_SENDER_DOMAIN,
)

data class LastStatus(
    val timeMs: Long = 0L,
    val sender: String = "",
    val result: String = "",
)

object ConfigStore {
    private const val PREFS = "settings"
    private const val KEY_PATH = "maildir_path"
    private const val KEY_TO = "to_address"
    private const val KEY_DOMAIN = "sender_domain"
    private const val KEY_LAST_TIME = "last_time"
    private const val KEY_LAST_SENDER = "last_sender"
    private const val KEY_LAST_RESULT = "last_result"

    fun load(context: Context): AppSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AppSettings(
            maildirPath = prefs.getString(KEY_PATH, "").orEmpty(),
            toAddress = prefs.getString(KEY_TO, "sms2maildir@localhost").orEmpty(),
            senderDomain = prefs.getString(KEY_DOMAIN, DEFAULT_SENDER_DOMAIN).orEmpty(),
        )
    }

    fun setMaildirPath(context: Context, path: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PATH, path).apply()
    }

    fun setToAddress(context: Context, address: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TO, address).apply()
    }

    fun setSenderDomain(context: Context, domain: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_DOMAIN, domain).apply()
    }

    fun recordLast(context: Context, timeMs: Long, sender: String, result: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_TIME, timeMs)
            .putString(KEY_LAST_SENDER, sender)
            .putString(KEY_LAST_RESULT, result)
            .apply()
    }

    fun lastStatus(context: Context): LastStatus {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return LastStatus(
            timeMs = prefs.getLong(KEY_LAST_TIME, 0L),
            sender = prefs.getString(KEY_LAST_SENDER, "").orEmpty(),
            result = prefs.getString(KEY_LAST_RESULT, "").orEmpty(),
        )
    }
}
