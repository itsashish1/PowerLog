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
}
