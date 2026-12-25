package com.example.myapplication.powerlog

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Reads SMS directly from Android's SMS database (the same store Google Messages uses)
 * strictly filtered to the phone number configured in Settings.
 */
object SmsRepository {

    private val _smsUpdated = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val smsUpdated = _smsUpdated.asSharedFlow()

    fun hasSmsPermissions(context: Context): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS)
        val receive = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS)
        return read == PackageManager.PERMISSION_GRANTED && receive == PackageManager.PERMISSION_GRANTED
    }

    fun hasReadSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /**
     * Scans `content://sms/inbox` and keeps ONLY power/motor alert SMS sent by [targetNumber].
     * Switching the number in Settings immediately re-runs this with the new number.
     */
    fun scanInboxForNumber(context: Context, targetNumber: String): List<ParsedSmsEvent> {
        if (targetNumber.isBlank() || !hasReadSmsPermission(context)) return emptyList()
        val minDate = PowerLogPrefs.getStartDateMillis(context)

        val events = mutableListOf<ParsedSmsEvent>()
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.DATE,
            Telephony.Sms.BODY,
        )

        runCatching {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val addressCol = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val dateCol = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val bodyCol = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)

                while (cursor.moveToNext()) {
                    val address = cursor.getString(addressCol).orEmpty()
                    if (!SmsParser.phoneNumbersMatch(address, targetNumber)) continue
                    val body = cursor.getString(bodyCol).orEmpty()
                    val date = cursor.getLong(dateCol)
                    if (date < minDate) continue
                    val id = cursor.getString(idCol).orEmpty()
                    SmsParser.parse(id = id, sender = address, timestampMillis = date, body = body)
                        ?.let(events::add)
                }
            }
        }

        return events.sortedBy { it.timestampMillis }
    }

    /**
     * Called by [PowerLogSmsReceiver] whenever a live SMS matches the active number.
     * Merges into the cached list so the UI updates immediately even before Android
     * finishes committing the incoming SMS row to the inbox provider.
     */
    fun onIncomingEvent(context: Context, event: ParsedSmsEvent) {
        val minDate = PowerLogPrefs.getStartDateMillis(context)
        if (event.timestampMillis < minDate) return
        val activeNumber = PowerLogPrefs.getSmsNumber(context)
        if (!SmsParser.phoneNumbersMatch(event.sender, activeNumber)) return

        val existing = PowerLogPrefs.loadCachedEvents(context, activeNumber)
            .filter { it.timestampMillis >= minDate }
            .toMutableList()
        val duplicate = existing.any {
            it.rawBody == event.rawBody && kotlin.math.abs(it.timestampMillis - event.timestampMillis) < 5_000L
        }
        if (!duplicate) {
            existing.add(event)
            PowerLogPrefs.saveCachedEvents(context, activeNumber, existing.sortedBy { it.timestampMillis })
        }
        _smsUpdated.tryEmit(Unit)
    }

    fun notifyUpdated() {
        _smsUpdated.tryEmit(Unit)
    }
}
