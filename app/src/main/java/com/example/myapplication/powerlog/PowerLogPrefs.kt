package com.example.myapplication.powerlog

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight 100% offline SharedPreferences storage for the watched SMS number,
 * parser settings, and locally cached controller SMS events.
 */
object PowerLogPrefs {
    private const val PREFS_NAME = "powerlog_prefs"
    private const val KEY_SMS_NUMBER = "sms_number"
    private const val KEY_PARSE_FIELDS = "parse_fields"
    private const val KEY_SPLIT_MIDNIGHT = "split_at_midnight"
    private const val KEY_LAST_SCAN = "last_scan_time"
    private const val KEY_START_DATE = "start_date_millis"
    private const val KEY_CACHED_EVENTS = "cached_sms_events"
    private const val KEY_DRIVE_BACKUP_URL = "drive_backup_url"
    private const val KEY_DRIVE_BACKUP_SECRET = "drive_backup_secret"
    private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
    private const val KEY_LAST_BACKUP_TIME_MS = "last_backup_time_ms"
    private const val KEY_LAST_BACKUP_STATUS = "last_backup_status"
    private const val KEY_LAST_BACKUP_FILE = "last_backup_file"
    private const val KEY_LAST_LOCAL_BACKUP_MS = "last_local_backup_ms"
    private const val KEY_LAST_LOCAL_BACKUP_FILE = "last_local_backup_file"

    val defaultParseFields = listOf("Voltage", "Current", "Motor", "Trip")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSmsNumber(context: Context): String =
        prefs(context).getString(KEY_SMS_NUMBER, "")?.trim().orEmpty()

    fun setSmsNumber(context: Context, number: String) {
        val cleaned = number.trim()
        prefs(context).edit()
            .putString(KEY_SMS_NUMBER, cleaned)
            .apply()
    }

    fun getParseFields(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_PARSE_FIELDS, null) ?: return defaultParseFields
        return raw.split("|").filter { it.isNotBlank() }
    }

    fun setParseFields(context: Context, fields: List<String>) {
        prefs(context).edit()
            .putString(KEY_PARSE_FIELDS, fields.joinToString("|"))
            .apply()
    }

    fun isSplitAtMidnight(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SPLIT_MIDNIGHT, true)

    fun setSplitAtMidnight(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_SPLIT_MIDNIGHT, enabled)
            .apply()
    }

    fun getLastScanTime(context: Context): String =
        prefs(context).getString(KEY_LAST_SCAN, "Never") ?: "Never"

    fun setLastScanTime(context: Context, value: String) {
        prefs(context).edit()
            .putString(KEY_LAST_SCAN, value)
            .apply()
    }

    fun getStartDateMillis(context: Context): Long =
        prefs(context).getLong(KEY_START_DATE, defaultStartDateMillis())

    fun setStartDateMillis(context: Context, millis: Long) {
        prefs(context).edit()
            .putLong(KEY_START_DATE, millis)
            .apply()
    }

    fun saveCachedEvents(context: Context, number: String, events: List<ParsedSmsEvent>) {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("sender", e.sender)
                    put("timestamp", e.timestampMillis)
                    put("rawBody", e.rawBody)
                    put("powerState", e.powerState.name)
                    put("motorOn", e.motorOn ?: JSONObject.NULL)
                    put("voltage", e.voltage ?: JSONObject.NULL)
                    put("current", e.current ?: JSONObject.NULL)
                    put("mode", e.mode ?: JSONObject.NULL)
                    put("trip", e.trip)
                    put("totalRun", e.totalRun ?: JSONObject.NULL)
                },
            )
        }
        val wrapper = JSONObject().apply {
            put("number", SmsParser.normalizePhoneKey(number))
            put("events", arr)
        }
        prefs(context).edit()
            .putString(KEY_CACHED_EVENTS, wrapper.toString())
            .apply()
    }

    fun loadCachedEvents(context: Context, activeNumber: String): List<ParsedSmsEvent> {
        val raw = prefs(context).getString(KEY_CACHED_EVENTS, null) ?: return emptyList()
        return runCatching {
            val wrapper = JSONObject(raw)
            val savedKey = wrapper.optString("number")
            val activeKey = SmsParser.normalizePhoneKey(activeNumber)
            if (activeKey.isEmpty() || savedKey != activeKey) return emptyList()
            val arr = wrapper.optJSONArray("events") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ParsedSmsEvent(
                            id = o.getString("id"),
                            sender = o.optString("sender"),
                            timestampMillis = o.getLong("timestamp"),
                            rawBody = o.optString("rawBody"),
                            powerState = runCatching {
                                IntervalState.valueOf(o.getString("powerState"))
                            }.getOrDefault(IntervalState.ON),
                            motorOn = if (o.isNull("motorOn")) null else o.getBoolean("motorOn"),
                            voltage = if (o.isNull("voltage")) null else o.optString("voltage"),
                            current = if (o.isNull("current")) null else o.optString("current"),
                            mode = if (o.isNull("mode")) null else o.optString("mode"),
                            trip = o.optString("trip", "Normal"),
                            totalRun = if (o.isNull("totalRun")) null else o.optString("totalRun"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearCachedEvents(context: Context) {
        prefs(context).edit().remove(KEY_CACHED_EVENTS).apply()
    }

    fun getRawCachedEventsJson(context: Context): String? =
        prefs(context).getString(KEY_CACHED_EVENTS, null)

    fun setRawCachedEventsJson(context: Context, json: String?) {
        val editor = prefs(context).edit()
        if (json.isNullOrBlank()) {
            editor.remove(KEY_CACHED_EVENTS)
        } else {
            editor.putString(KEY_CACHED_EVENTS, json)
        }
        editor.apply()
    }

    // --- Google Drive Midnight Auto-Backup (Apps Script Webhook) ---

    fun getDriveBackupUrl(context: Context): String =
        prefs(context).getString(KEY_DRIVE_BACKUP_URL, "")?.trim().orEmpty()

    fun setDriveBackupUrl(context: Context, url: String) {
        prefs(context).edit().putString(KEY_DRIVE_BACKUP_URL, url.trim()).apply()
    }

    fun getDriveBackupSecret(context: Context): String =
        prefs(context).getString(KEY_DRIVE_BACKUP_SECRET, "")?.trim().orEmpty()

    fun setDriveBackupSecret(context: Context, secret: String) {
        prefs(context).edit().putString(KEY_DRIVE_BACKUP_SECRET, secret.trim()).apply()
    }

    fun isAutoBackupEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_BACKUP_ENABLED, true)

    fun setAutoBackupEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled).apply()
    }

    fun getLastLocalBackupTimeMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_LOCAL_BACKUP_MS, 0L)

    fun getLastLocalBackupFileName(context: Context): String =
        prefs(context).getString(KEY_LAST_LOCAL_BACKUP_FILE, "") ?: ""

    fun recordLocalBackupResult(context: Context, timeMs: Long, fileName: String) {
        prefs(context).edit()
            .putLong(KEY_LAST_LOCAL_BACKUP_MS, timeMs)
            .putString(KEY_LAST_LOCAL_BACKUP_FILE, fileName)
            .apply()
    }

    fun getLastBackupTimeMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_BACKUP_TIME_MS, 0L)

    fun getLastBackupStatus(context: Context): String =
        prefs(context).getString(KEY_LAST_BACKUP_STATUS, "") ?: ""

    fun getLastBackupFileName(context: Context): String =
        prefs(context).getString(KEY_LAST_BACKUP_FILE, "") ?: ""

    fun recordBackupResult(context: Context, timeMs: Long, status: String, fileName: String = "") {
        prefs(context).edit()
            .putLong(KEY_LAST_BACKUP_TIME_MS, timeMs)
            .putString(KEY_LAST_BACKUP_STATUS, status)
            .apply {
                if (fileName.isNotBlank()) putString(KEY_LAST_BACKUP_FILE, fileName)
            }
            .apply()
    }
}
