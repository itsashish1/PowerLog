package com.example.myapplication.powerlog

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Receives live incoming SMS broadcasts (same messages displayed in Google Messages).
 * Dynamically reads the active SMS number from [PowerLogPrefs] on every message, so
 * changing the number in Settings takes effect immediately without restarting the app.
 */
class PowerLogSmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val configuredNumber = PowerLogPrefs.getSmsNumber(context)
        if (configuredNumber.isBlank()) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        // Reassemble multi-part SMS by sender address
        val groupedBySender = linkedMapOf<String, Pair<Long, StringBuilder>>()
        messages.forEach { sms ->
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress.orEmpty()
            val entry = groupedBySender.getOrPut(sender) {
                sms.timestampMillis to StringBuilder()
            }
            entry.second.append(sms.displayMessageBody ?: sms.messageBody.orEmpty())
        }

        val timeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)

        groupedBySender.forEach { (sender, pair) ->
            if (!SmsParser.phoneNumbersMatch(sender, configuredNumber)) return@forEach
            val (timestamp, bodyBuilder) = pair
            val body = bodyBuilder.toString()
            val parsed = SmsParser.parse(
                id = "live_$timestamp",
                sender = sender,
                timestampMillis = timestamp,
                body = body,
            ) ?: return@forEach

            PowerLogPrefs.setLastScanTime(context, timeFmt.format(Date(timestamp)))
            SmsRepository.onIncomingEvent(context, parsed)
        }
    }
}
