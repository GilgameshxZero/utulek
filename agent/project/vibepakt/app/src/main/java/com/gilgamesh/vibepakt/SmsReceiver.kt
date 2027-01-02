package com.gilgamesh.vibepakt

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.PhoneNumberUtils
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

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
        val toNumber = formatToNumber(context, resolveDestinationNumber(context, intent))
        val bytes = Maildir.buildMessage(
            sender,
            body,
            timestamp,
            toNumber,
            settings.senderDomain,
        )

        val result = if (settings.maildirPath.isBlank()) {
            WriteResult(false, error = "No maildir configured")
        } else {
            Maildir.deliver(settings.maildirPath, bytes, timestamp)
        }
        if (result.ok) {
            ConfigStore.recordLast(context, timestamp, "Stored")
        } else {
            val saved = runCatching { PendingStore.save(context, bytes, timestamp) }.isSuccess
            val detail = result.error?.lineSequence()?.firstOrNull()?.take(80).orEmpty()
            val label = when {
                saved && detail.isBlank() -> "Pending"
                saved -> "Pending · $detail"
                detail.isBlank() -> "Failed"
                else -> "Failed · $detail"
            }
            ConfigStore.recordLast(context, timestamp, label)
        }
    }

    companion object {
        const val SMS_RECEIVED_ACTION = "android.provider.Telephony.SMS_RECEIVED"
        private const val EXTRA_SUBSCRIPTION = "subscription"

        private fun resolveDestinationNumber(context: Context, intent: Intent): String {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                ?: return ""
            val subId = intent.getIntExtra(
                EXTRA_SUBSCRIPTION,
                SubscriptionManager.INVALID_SUBSCRIPTION_ID,
            )
            val numbers = mutableListOf<String?>()
            if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                numbers += runCatching { tm.createForSubscriptionId(subId).line1Number }.getOrNull()
                numbers += runCatching {
                    SubscriptionManager.from(context).getActiveSubscriptionInfo(subId)?.number
                }.getOrNull()
            }
            numbers += runCatching { tm.line1Number }.getOrNull()
            numbers += runCatching {
                val manager = SubscriptionManager.from(context)
                val defaultSub = SubscriptionManager.getDefaultDataSubscriptionId()
                manager.getActiveSubscriptionInfo(
                    if (defaultSub != SubscriptionManager.INVALID_SUBSCRIPTION_ID) defaultSub
                    else SubscriptionManager.getDefaultSubscriptionId(),
                )?.number
            }.getOrNull()
            return numbers
                .mapNotNull { it?.trim() }
                .firstOrNull { it.isNotEmpty() }
                .orEmpty()
        }

        private fun formatToNumber(context: Context, raw: String): String {
            val value = raw.trim()
            if (value.isEmpty()) return ""
            if (value.startsWith("+")) return value
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val iso = (tm?.networkCountryIso ?: tm?.simCountryIso).orEmpty().uppercase()
            if (iso.isNotEmpty()) {
                runCatching { PhoneNumberUtils.formatNumberToE164(value, iso) }
                    .getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
            }
            val digits = value.filter { it.isDigit() }
            return when {
                digits.length == 10 -> "+1$digits"
                digits.isNotEmpty() -> "+$digits"
                else -> value
            }
        }
    }
}
