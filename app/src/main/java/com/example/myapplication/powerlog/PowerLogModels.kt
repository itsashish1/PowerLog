package com.example.myapplication.powerlog

import androidx.compose.runtime.Immutable
import java.util.Calendar

enum class PowerLogTab(val label: String) {
    Home("Home"),
    Graph("Graph"),
    Log("Log"),
    Hisab("Hisab"),
    Settings("Settings"),
}

enum class LogRange(val label: String) {
    Day("Day"),
    Week("Week"),
    Month("Month"),
    Life("Life"),
}

enum class GraphRange(val label: String, val days: Int?) {
    D7("7D", 7),
    D14("14D", 14),
    D30("30D", 30),
    Custom("Dates", null),
}

enum class IntervalState {
    ON,
    OFF,
}

@Immutable
data class PowerMetric(
    val label: String,
    val value: String,
    val showActiveDot: Boolean = false,
)

@Immutable
data class PowerInterval(
    val id: String,
    val state: IntervalState,
    val startTime: String,
    val endTime: String,
    val duration: String,
    val detail: String,
    val dayStartMillis: Long = 0L,
    val durationMillis: Long = 0L,
    val startMillis: Long = 0L,
    val sessionKey: String = "",
)

@Immutable
data class LogDayGroup(
    val dateHeader: String,
    val summary: String,
    val sessions: List<PowerInterval>,
    val dayStartMillis: Long = 0L,
)

@Immutable
data class LogRangeSummary(
    val totalOn: String,
    val totalOff: String,
    val groups: List<LogDayGroup>,
    val totalMotorOn: String = "00h 00m",
    val totalMotorOff: String = "00h 00m",
)

@Immutable
data class DailyRuntimePoint(
    val dayStartMillis: Long,
    val shortLabel: String,
    val fullDateLabel: String,
    val powerOnMillis: Long,
    val powerOffMillis: Long,
    val motorOnMillis: Long,
    val sessionCount: Int,
) {
    val powerOnHours: Float
        get() = (powerOnMillis / 3_600_000f)

    val powerOffHours: Float
        get() = (powerOffMillis / 3_600_000f)
}

@Immutable
data class DateFilter(
    val startMillis: Long? = null,
    val endMillis: Long? = null,
) {
    val isActive: Boolean
        get() = startMillis != null && endMillis != null
}

@Immutable
data class HomeUiState(
    val isPowerOn: Boolean = true,
    val isMotorOn: Boolean = true,
    val heroDuration: String = "05h 42m",
    val todayOnDuration: String = "05h 42m",
    val offDuration: String = "03h 18m",
    val todayPowerOnDuration: String = "05h 42m",
    val todayPowerOffDuration: String = "03h 18m",
    val lastSmsTimestamp: String = "25 Dec, 09:41 AM",
    val senderLabel: String = "+91 98400 12345",
    val metrics: List<PowerMetric> = listOf(
        PowerMetric(label = "VOLTAGE", value = "412 V"),
        PowerMetric(label = "CURRENT", value = "6.8 A"),
        PowerMetric(label = "MOTOR", value = "Running", showActiveDot = true),
        PowerMetric(label = "TRIP", value = "Normal"),
    ),
    val recentIntervals: List<PowerInterval> = listOf(
        PowerInterval(
            id = "r1",
            state = IntervalState.ON,
            startTime = "04:15 AM",
            endTime = "Now",
            duration = "05h 42m",
            detail = "412 V · 6.8 A · Motor ON",
        ),
        PowerInterval(
            id = "r2",
            state = IntervalState.OFF,
            startTime = "00:57 AM",
            endTime = "04:15 AM",
            duration = "03h 18m",
            detail = "Mains fail",
        ),
        PowerInterval(
            id = "r3",
            state = IntervalState.ON,
            startTime = "07:32 PM",
            endTime = "00:57 AM",
            duration = "05h 25m",
            detail = "24 Dec · 408 V · 6.5 A · Motor ON",
        ),
    ),
)

@Immutable
data class SettingsUiState(
    val smsNumber: String = "",
    val parseFields: List<String> = listOf("Voltage", "Current", "Motor", "Trip"),
    val lastScanTime: String = "Never",
    val matchedSmsCount: Int = 0,
    val hasSmsPermission: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val startDateMillis: Long = defaultStartDateMillis(),
    val startDateLabel: String = "21 Dec 2026",
    val sessionCount: Int = 0,
    val csvSizeLabel: String = "0 KB",
    val keepFormat: String = "Daily summary",
    val splitAtMidnight: Boolean = true,
    val xiaomiPermissionsOk: Boolean = false,
    val currentRatePerHour: Double = 30.0,
    val rateHistory: List<RateEntry> = emptyList(),
    val people: List<Person> = emptyList(),
    val paymentCount: Int = 0,
    val driveBackupUrl: String = "",
    val driveBackupSecret: String = "",
    val autoBackupEnabled: Boolean = false,
    val lastBackupLabel: String = "Never",
    val lastBackupStatus: String = "",
    val isBackupInProgress: Boolean = false,
) {
    val parseFieldsSummary: String
        get() = if (parseFields.isEmpty()) "None selected" else parseFields.joinToString(", ")

    val smsNumberDisplay: String
        get() = smsNumber.ifBlank { "Not set · tap to add" }
}

fun defaultStartDateMillis(): Long = Calendar.getInstance().apply {
    set(Calendar.YEAR, 2026)
    set(Calendar.MONTH, Calendar.DECEMBER)
    set(Calendar.DAY_OF_MONTH, 21)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

object PowerLogSampleData {

    val home = HomeUiState()

    val sampleDailyPoints: List<DailyRuntimePoint> by lazy {
        val baseDays = listOf(
            Triple(21, 14.8f, 9.2f) to 5.4f,
            Triple(22, 19.2f, 4.8f) to 7.8f,
            Triple(23, 17.5f, 6.5f) to 6.9f,
            Triple(24, 16.1f, 7.9f) to 6.2f,
            Triple(25, 11.6f, 0.55f) to 4.1f,
        )
        baseDays.map { (info, motorHours) ->
            val (day, onH, offH) = info
            val dayMs = Calendar.getInstance().apply {
                set(2026, Calendar.DECEMBER, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            DailyRuntimePoint(
                dayStartMillis = dayMs,
                shortLabel = "$day",
                fullDateLabel = "$day Dec 2026",
                powerOnMillis = (onH * 3_600_000f).toLong(),
                powerOffMillis = (offH * 3_600_000f).toLong(),
                motorOnMillis = (motorHours * 3_600_000f).toLong(),
                sessionCount = if (day == 25) 5 else 4,
            )
        }
    }

    private fun dayStart(day: Int): Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, day, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val dayGroups = listOf(
        LogDayGroup(
            dateHeader = "TODAY · 25 DEC",
            summary = "ON 05h 42m · OFF 03h 18m",
            dayStartMillis = dayStart(25),
            sessions = listOf(
                PowerInterval("d1", IntervalState.ON, "04:15 AM", "Now", "05h 42m", "412 V · 6.8 A · Motor ON", dayStart(25)),
                PowerInterval("d2", IntervalState.OFF, "00:57 AM", "04:15 AM", "03h 18m", "Mains fail", dayStart(25)),
            ),
        ),
    )

    private val weekGroups = listOf(
        dayGroups.first(),
        LogDayGroup(
            dateHeader = "YESTERDAY · 24 DEC",
            summary = "ON 16h 05m · OFF 07h 55m",
            dayStartMillis = dayStart(24),
            sessions = listOf(
                PowerInterval("w1", IntervalState.ON, "07:32 PM", "12:00 AM", "04h 28m", "408 V · 6.5 A · Motor ON", dayStart(24)),
                PowerInterval("w2", IntervalState.OFF, "04:10 PM", "07:32 PM", "03h 22m", "Mains fail", dayStart(24)),
                PowerInterval("w3", IntervalState.ON, "04:33 AM", "04:10 PM", "11h 37m", "414 V · 6.9 A · Motor ON", dayStart(24)),
                PowerInterval("w4", IntervalState.OFF, "12:00 AM", "04:33 AM", "04h 33m", "Mains fail", dayStart(24)),
            ),
        ),
        LogDayGroup(
            dateHeader = "23 DEC",
            summary = "ON 17h 28m · OFF 06h 32m",
            dayStartMillis = dayStart(23),
            sessions = listOf(
                PowerInterval("w5", IntervalState.ON, "06:15 PM", "12:00 AM", "05h 45m", "410 V · 6.7 A · Motor ON", dayStart(23)),
                PowerInterval("w6", IntervalState.OFF, "11:43 AM", "06:15 PM", "06h 32m", "Mains fail", dayStart(23)),
                PowerInterval("w7", IntervalState.ON, "12:00 AM", "11:43 AM", "11h 43m", "413 V · 6.8 A · Motor ON", dayStart(23)),
            ),
        ),
    )

    private val monthGroups = weekGroups + listOf(
        LogDayGroup(
            dateHeader = "22 DEC",
            summary = "ON 19h 12m · OFF 04h 48m",
            dayStartMillis = dayStart(22),
            sessions = listOf(
                PowerInterval("m1", IntervalState.ON, "04:48 AM", "12:00 AM", "19h 12m", "415 V · 7.0 A · Motor ON", dayStart(22)),
                PowerInterval("m2", IntervalState.OFF, "12:00 AM", "04:48 AM", "04h 48m", "Mains fail", dayStart(22)),
            ),
        ),
        LogDayGroup(
            dateHeader = "21 DEC",
            summary = "ON 14h 50m · OFF 09h 10m",
            dayStartMillis = dayStart(21),
            sessions = listOf(
                PowerInterval("m3", IntervalState.ON, "09:10 AM", "12:00 AM", "14h 50m", "409 V · 6.6 A · Motor ON", dayStart(21)),
                PowerInterval("m4", IntervalState.OFF, "12:00 AM", "09:10 AM", "09h 10m", "Mains fail", dayStart(21)),
            ),
        ),
    )

    fun summaryFor(range: LogRange): LogRangeSummary = when (range) {
        LogRange.Day -> LogRangeSummary("05h 42m", "03h 18m", dayGroups, "05h 42m", "03h 18m")
        LogRange.Week -> LogRangeSummary("39h 15m", "17h 45m", weekGroups, "39h 15m", "17h 45m")
        LogRange.Month -> LogRangeSummary("73h 17m", "31h 43m", monthGroups, "73h 17m", "31h 43m")
        LogRange.Life -> LogRangeSummary("73h 17m", "31h 43m", monthGroups, "73h 17m", "31h 43m")
    }

    val allParseFields = listOf("Voltage", "Current", "Motor", "Trip", "Mode", "Total Run")
}
