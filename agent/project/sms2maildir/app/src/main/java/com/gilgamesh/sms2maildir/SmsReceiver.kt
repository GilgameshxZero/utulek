package com.gilgamesh.sms2maildir

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SMS_RECEIVED_ACTION) return
        val messages = runCatching {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)
        }.getOrNull() ?: return
        if (messages.isEmpty()) return

        val sender = messages.firstNotNullOfOrNull { it.originatingAddress ?: it.displayOriginatingAddress }
            ?: "unknown"
        val body = buildString {
            for (message in messages) append(message.messageBody.orEmpty())
        }
        val timestamp = messages.firstNotNullOfOrNull { it.timestampMillis }
            ?.takeIf { it > 0 } ?: System.currentTimeMillis()
        val settings = ConfigStore.load(context)
        val bytes = Maildir.buildMessage(
            sender,
            body,
            timestamp,
            settings.toAddress,
            settings.senderDomain,
        )

        val result = if (settings.maildirPath.isBlank()) {
            WriteResult(false, error = "No maildir configured")
        } else {
            Maildir.deliver(settings.maildirPath, bytes, timestamp)
        }
        if (result.ok) {
            ConfigStore.recordLast(context, timestamp, sender, "Stored")
        } else {
            val saved = runCatching { PendingStore.save(context, bytes, timestamp) }.isSuccess
            val detail = result.error?.lineSequence()?.firstOrNull()?.take(80).orEmpty()
            val label = when {
                saved && detail.isBlank() -> "Pending"
                saved -> "Pending · $detail"
                detail.isBlank() -> "Failed"
                else -> "Failed · $detail"
            }
            ConfigStore.recordLast(context, timestamp, sender, label)
        }
    }

    companion object {
        const val SMS_RECEIVED_ACTION = "android.provider.Telephony.SMS_RECEIVED"
    }
}
