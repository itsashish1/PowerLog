package com.example.myapplication.powerlog

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Immutable
data class ParsedSmsEvent(
    val id: String,
    val sender: String,
    val timestampMillis: Long,
    val rawBody: String,
    val powerState: IntervalState,
    val motorOn: Boolean?,
    val voltage: String?,
    val current: String?,
    val mode: String?,
    val trip: String,
    val totalRun: String?,
)

data class ComputedPowerLog(
    val home: HomeUiState,
    val summaries: Map<LogRange, LogRangeSummary>,
    val dailyPoints: List<DailyRuntimePoint>,
    val totalSessionCount: Int,
    val eventCount: Int,
)

/**
 * Parser tuned specifically for 4G GSM ECO 1PC starter controller SMS alerts:
 * - MAINS FAIL / MOTOR : OFF / MODE : AUTO / SMS :+91... / SD TIMER: 00 sec
 * - POWER BACK / MOTOR : ON|OFF / CURRENT : 14.7A / VOLTAGE : 194V / MODE : AUTO / TOTAL RUN : 32 hr 35 min
 * - MOTOR : ON|OFF / CURRENT : 16.0A / VOLTAGE : 211V / MODE : AUTO / CALL :+91...
 *
 * Personal chat replies (e.g. "1min") from the same contact are ignored automatically.
 */
object SmsParser {

    /**
     * Keep only controller SMS data from 21 Dec 2026 00:00:00 (local time) onwards.
     * Everything on or before 20 Dec 2026 is excluded inside PowerLog (phone SMS inbox is untouched).
     */
    val MIN_DATA_DATE_MILLIS: Long by lazy {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 21)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private val voltageRegex = Regex("""(?i)VOLTAGE\s*[:=\s]\s*(\d+(?:\.\d+)?)\s*V?""")
    private val currentRegex = Regex("""(?i)CURRENT\s*[:=\s]\s*(\d+(?:\.\d+)?)\s*A?""")
    private val motorRegex = Regex("""(?i)MOTOR\s*[:=\s]\s*(ON|OFF)""")
    private val modeRegex = Regex("""(?i)MODE\s*[:=\s]\s*([A-Z]+)""")
    private val totalRunRegex = Regex("""(?i)TOTAL\s*RUN\s*[:=\s]\s*([^\r\n]+)""")

    private val powerOffMarkers = listOf("MAINS FAIL", "POWER FAIL", "POWER OFF", "SUPPLY FAIL", "MAINS OFF")
    private val powerOnMarkers = listOf("POWER BACK", "POWER ON", "MAINS OK", "MAINS BACK", "SUPPLY OK")

    private val tripMatchers = listOf(
        "OVERLOAD" to "Overload",
        "DRY RUN" to "Dry Run",
        "PHASE FAIL" to "Phase Fail",
        "SINGLE PHAS" to "Phase Fail",
        "SPP" to "Phase Fail",
        "LOW VOLT" to "Low Volt",
        "HIGH VOLT" to "High Volt",
        "TRIP" to "Trip",
    )

    /**
     * Normalizes a phone number so +919999900001, +91 99999 00001, 09999900001,
     * and 9999900001 all resolve to the same 10-digit key. Alphanumeric sender IDs
     * (e.g. VK-POWER) are matched uppercase without separators.
     */
    fun normalizePhoneKey(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val digits = trimmed.filter { it.isDigit() }
        return if (digits.length >= 10) {
            digits.takeLast(10)
        } else if (digits.isNotEmpty() && trimmed.none { it.isLetter() }) {
            digits
        } else {
            trimmed.uppercase(Locale.US).filter { it.isLetterOrDigit() }
        }
    }

    fun phoneNumbersMatch(sender: String, configuredTarget: String): Boolean {
        val targetKey = normalizePhoneKey(configuredTarget)
        if (targetKey.isEmpty()) return false
        val senderKey = normalizePhoneKey(sender)
        return senderKey.isNotEmpty() && senderKey == targetKey
    }

    fun isPowerLogSms(body: String): Boolean {
        val upper = body.uppercase(Locale.US)
        if (powerOffMarkers.any { upper.contains(it) }) return true
        if (powerOnMarkers.any { upper.contains(it) }) return true
        if (motorRegex.containsMatchIn(body)) return true
        if (voltageRegex.containsMatchIn(body) && upper.contains("MODE")) return true
        if (upper.contains("4G GSM ECO") || upper.contains("TOTAL RUN")) return true
        return false
    }

    fun parse(
        id: String,
        sender: String,
        timestampMillis: Long,
        body: String,
    ): ParsedSmsEvent? {
        if (!isPowerLogSms(body)) return null
        val upper = body.uppercase(Locale.US)

        val voltage = voltageRegex.find(body)?.groupValues?.get(1)?.let { "$it V" }
        val current = currentRegex.find(body)?.groupValues?.get(1)?.let { "$it A" }
        val motorOn = motorRegex.find(body)?.groupValues?.get(1)?.uppercase(Locale.US)?.let { it == "ON" }
        val mode = modeRegex.find(body)?.groupValues?.get(1)?.lowercase(Locale.US)
            ?.replaceFirstChar { it.titlecase(Locale.US) }
        val totalRun = totalRunRegex.find(body)?.groupValues?.get(1)?.trim()?.let(::formatTotalRun)

        val trip = tripMatchers.firstOrNull { (marker, _) -> upper.contains(marker) }?.second ?: "Normal"

        val powerState = when {
            powerOffMarkers.any { upper.contains(it) } -> IntervalState.OFF
            powerOnMarkers.any { upper.contains(it) } -> IntervalState.ON
            motorOn == true || voltage != null -> IntervalState.ON
            else -> IntervalState.OFF
        }

        return ParsedSmsEvent(
            id = id,
            sender = sender,
            timestampMillis = timestampMillis,
            rawBody = body.trim(),
            powerState = powerState,
            motorOn = motorOn,
            voltage = voltage,
            current = current,
            mode = mode,
            trip = trip,
            totalRun = totalRun,
        )
    }

    private fun formatTotalRun(raw: String): String {
        val compact = raw
            .replace(Regex("(?i)\\s*hrs?\\s*"), "h ")
            .replace(Regex("(?i)\\s*mins?\\s*"), "m")
            .trim()
        return compact.ifBlank { raw }
    }

    private data class RawSegment(
        val state: IntervalState,
        val startMillis: Long,
        val endMillis: Long,
        val isOngoing: Boolean,
        val detail: String,
        val motorOn: Boolean? = null,
    )

    private fun isExplicitPowerEvent(body: String): Boolean {
        val upper = body.uppercase(Locale.US)
        return powerOffMarkers.any { upper.contains(it) } || powerOnMarkers.any { upper.contains(it) }
    }

    private fun shouldStartNewDisplaySegment(
        prev: ParsedSmsEvent,
        next: ParsedSmsEvent,
    ): Boolean {
        // Always split on power state change (ON <-> OFF)
        if (prev.powerState != next.powerState) return true
        // Always split when motor state changes (Motor ON <-> Motor OFF) during POWER ON
        if (prev.powerState == IntervalState.ON && prev.motorOn != next.motorOn) return true
        // Split only when a fresh POWER BACK arrives well after a previous ON event
        // (covers a missed MAINS FAIL without duplicating rapid/duplicate retries)
        val nextUpper = next.rawBody.uppercase(Locale.US)
        if (prev.powerState == IntervalState.ON &&
            powerOnMarkers.any { nextUpper.contains(it) } &&
            (next.timestampMillis - prev.timestampMillis) >= 300_000L
        ) {
            return true
        }
        // Split if trip status changed
        if (prev.trip != next.trip) return true
        return false
    }

    private fun floorToMinuteMillis(millis: Long): Long = (millis / 60_000L) * 60_000L

    fun computePowerLog(
        events: List<ParsedSmsEvent>,
        configuredNumber: String,
        parseFields: List<String>,
        splitAtMidnight: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        minDateMillis: Long = MIN_DATA_DATE_MILLIS,
    ): ComputedPowerLog {
        val nowMin = floorToMinuteMillis(nowMillis)
        val sorted = events
            .filter { it.timestampMillis >= minDateMillis }
            .sortedBy { it.timestampMillis }
            .map { it.copy(timestampMillis = floorToMinuteMillis(it.timestampMillis)) }
        if (sorted.isEmpty()) {
            return ComputedPowerLog(
                home = HomeUiState(
                    isPowerOn = false,
                    heroDuration = "00h 00m",
                    todayOnDuration = "00h 00m",
                    offDuration = "00h 00m",
                    lastSmsTimestamp = "No matching SMS",
                    senderLabel = configuredNumber,
                    metrics = buildMetrics(null, parseFields),
                    recentIntervals = emptyList(),
                ),
                summaries = LogRange.entries.associateWith {
                    LogRangeSummary(totalOn = "00h 00m", totalOff = "00h 00m", groups = emptyList())
                },
                dailyPoints = emptyList(),
                totalSessionCount = 0,
                eventCount = 0,
            )
        }

        // 1. Power-only segments for accurate continuous hero ON/OFF duration & totals
        val powerSegments = mutableListOf<RawSegment>()
        var currentPowerState = sorted.first().powerState
        var powerSegStart = sorted.first().timestampMillis
        var lastPowerEvent = sorted.first()

        for (i in 1 until sorted.size) {
            val ev = sorted[i]
            if (ev.powerState != currentPowerState) {
                if (ev.timestampMillis >= powerSegStart) {
                    powerSegments += RawSegment(
                        state = currentPowerState,
                        startMillis = powerSegStart,
                        endMillis = ev.timestampMillis,
                        isOngoing = false,
                        detail = buildSegmentDetail(lastPowerEvent),
                        motorOn = lastPowerEvent.motorOn,
                    )
                }
                currentPowerState = ev.powerState
                powerSegStart = ev.timestampMillis
                lastPowerEvent = ev
            } else {
                lastPowerEvent = ev
            }
        }
        powerSegments += RawSegment(
            state = currentPowerState,
            startMillis = powerSegStart,
            endMillis = maxOf(nowMin, powerSegStart),
            isOngoing = true,
            detail = buildSegmentDetail(lastPowerEvent),
            motorOn = lastPowerEvent.motorOn,
        )

        // 2. Display segments for Recent Intervals & Log rows:
        //    split on power change, motor ON/OFF change, trip change, or repeated POWER BACK
        val displaySegments = mutableListOf<RawSegment>()
        var segStartEvent = sorted.first()
        var segLatestEvent = sorted.first()
        var segStart = segStartEvent.timestampMillis

        for (i in 1 until sorted.size) {
            val ev = sorted[i]
            if (shouldStartNewDisplaySegment(segLatestEvent, ev)) {
                displaySegments += RawSegment(
                    state = segStartEvent.powerState,
                    startMillis = segStart,
                    endMillis = maxOf(ev.timestampMillis, segStart),
                    isOngoing = false,
                    detail = buildSegmentDetail(segLatestEvent),
                    motorOn = segLatestEvent.motorOn,
                )
                segStartEvent = ev
                segLatestEvent = ev
                segStart = ev.timestampMillis
            } else {
                segLatestEvent = ev
            }
        }
        displaySegments += RawSegment(
            state = segStartEvent.powerState,
            startMillis = segStart,
            endMillis = maxOf(nowMin, segStart),
            isOngoing = true,
            detail = buildSegmentDetail(segLatestEvent),
            motorOn = segLatestEvent.motorOn,
        )

        val finalPowerSegments = if (splitAtMidnight) {
            powerSegments.flatMap(::splitSegmentByMidnight)
        } else {
            powerSegments
        }
        val finalDisplaySegments = if (splitAtMidnight) {
            displaySegments.flatMap(::splitSegmentByMidnight)
        } else {
            displaySegments
        }

        // Per-day points are ALWAYS split at midnight for accurate day-by-day bar charts
        val dailyDisplaySegments = displaySegments.flatMap(::splitSegmentByMidnight)
        val dailyPoints = buildDailyPoints(dailyDisplaySegments, nowMin)

        val latest = sorted.last()
        val lastVoltage = sorted.lastOrNull { it.voltage != null }?.voltage
        val lastCurrent = if (latest.motorOn == false && latest.current == null) {
            "0.0 A"
        } else {
            latest.current ?: sorted.lastOrNull { it.current != null }?.current
        }
        val effectiveLatest = latest.copy(
            voltage = latest.voltage ?: lastVoltage,
            current = lastCurrent,
            totalRun = latest.totalRun ?: sorted.lastOrNull { it.totalRun != null }?.totalRun,
            mode = latest.mode ?: sorted.lastOrNull { it.mode != null }?.mode,
        )

        val todayStart = startOfDayMillis(nowMin)
        val todayDisplaySegments = finalDisplaySegments.filter { it.endMillis > todayStart }
        val todayOnMs = todayDisplaySegments.filter { it.state == IntervalState.ON }
            .sumOf { (it.endMillis - maxOf(it.startMillis, todayStart)).coerceAtLeast(0L) }
        val todayOffMs = todayDisplaySegments.filter { it.state == IntervalState.OFF }
            .sumOf { (it.endMillis - maxOf(it.startMillis, todayStart)).coerceAtLeast(0L) }
        val todayMotorOnMs = todayDisplaySegments.filter { it.state == IntervalState.ON && it.motorOn == true }
            .sumOf { (it.endMillis - maxOf(it.startMillis, todayStart)).coerceAtLeast(0L) }
        val todayMotorOffMs = ((todayOnMs - todayMotorOnMs).coerceAtLeast(0L)) + todayOffMs

        // Continuous current Motor ON / Motor OFF segment for Home hero
        val isMotorCurrentlyOn = latest.powerState == IntervalState.ON && latest.motorOn == true
        var motorHeroStart = finalDisplaySegments.last().startMillis
        for (i in finalDisplaySegments.lastIndex downTo 0) {
            val seg = finalDisplaySegments[i]
            val segMotorOn = seg.state == IntervalState.ON && seg.motorOn == true
            if (segMotorOn == isMotorCurrentlyOn) {
                motorHeroStart = seg.startMillis
            } else {
                break
            }
        }
        val currentMotorDurationMs = (nowMin - motorHeroStart).coerceAtLeast(0L)
        val heroDuration = formatDuration(currentMotorDurationMs)
        val todayMotorOnDuration = formatDuration(todayMotorOnMs)
        val todayMotorOffDuration = formatDuration(todayMotorOffMs)
        val todayPowerOnDuration = formatDuration(todayOnMs)
        val todayPowerOffDuration = formatDuration(todayOffMs)

        val dateTimeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        val recentIntervals = finalDisplaySegments
            .asReversed()
            .take(3)
            .mapIndexed { idx, seg ->
                seg.toInterval(
                    id = "recent_$idx",
                    includeDateInDetail = !isSameDay(seg.startMillis, nowMin),
                )
            }

        val homeState = HomeUiState(
            isPowerOn = latest.powerState == IntervalState.ON,
            isMotorOn = isMotorCurrentlyOn,
            heroDuration = heroDuration,
            todayOnDuration = todayMotorOnDuration,
            offDuration = todayMotorOffDuration,
            todayPowerOnDuration = todayPowerOnDuration,
            todayPowerOffDuration = todayPowerOffDuration,
            lastSmsTimestamp = dateTimeFmt.format(Date(latest.timestampMillis)),
            senderLabel = configuredNumber,
            metrics = buildMetrics(effectiveLatest, parseFields),
            recentIntervals = recentIntervals,
        )

        val weekStart = daysAgoStartMillis(nowMin, 6)
        val monthStart = daysAgoStartMillis(nowMin, 29)

        val summaries = mapOf(
            LogRange.Day to buildRangeSummary(finalDisplaySegments.filter { it.endMillis > todayStart }, nowMin, "d"),
            LogRange.Week to buildRangeSummary(finalDisplaySegments.filter { it.endMillis > weekStart }, nowMin, "w"),
            LogRange.Month to buildRangeSummary(finalDisplaySegments.filter { it.endMillis > monthStart }, nowMin, "m"),
            LogRange.Life to buildRangeSummary(finalDisplaySegments, nowMin, "l"),
        )

        return ComputedPowerLog(
            home = homeState,
            summaries = summaries,
            dailyPoints = dailyPoints,
            totalSessionCount = finalDisplaySegments.size,
            eventCount = sorted.size,
        )
    }

    private fun buildDailyPoints(
        midnightSplitSegments: List<RawSegment>,
        nowMillis: Long,
    ): List<DailyRuntimePoint> {
        if (midnightSplitSegments.isEmpty()) return emptyList()
        val shortFmt = SimpleDateFormat("d", Locale.US)
        val fullFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val grouped = midnightSplitSegments
            .groupBy { startOfDayMillis(it.startMillis) }
            .toSortedMap()

        return grouped.map { (dayStart, segs) ->
            val onMs = segs.filter { it.state == IntervalState.ON }
                .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
            val offMs = segs.filter { it.state == IntervalState.OFF }
                .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
            val motorMs = segs.filter { it.state == IntervalState.ON && it.motorOn == true }
                .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
            val label = if (isSameDay(dayStart, nowMillis)) {
                "Today"
            } else {
                shortFmt.format(Date(dayStart))
            }
            DailyRuntimePoint(
                dayStartMillis = dayStart,
                shortLabel = label,
                fullDateLabel = fullFmt.format(Date(dayStart)),
                powerOnMillis = onMs,
                powerOffMillis = offMs,
                motorOnMillis = motorMs,
                sessionCount = segs.size,
            )
        }
    }

    /**
     * Converts a Material 3 DatePicker/DateRangePicker UTC midnight timestamp
     * into the corresponding local calendar day start (00:00:00.000 local time).
     * Fixes off-by-one / missing today bugs in timezones like IST (UTC+5:30).
     */
    fun utcPickerMillisToLocalDayStart(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun filterSummaryByDate(summary: LogRangeSummary, filter: DateFilter): LogRangeSummary {
        if (!filter.isActive) return summary
        val start = startOfDayMillis(filter.startMillis!!)
        val endExclusive = nextMidnightMillis(filter.endMillis!!)
        val filteredGroups = summary.groups.filter { group ->
            group.dayStartMillis in start until endExclusive
        }
        val allSessions = filteredGroups.flatMap { it.sessions }
        val totalOnMs = allSessions.filter { it.state == IntervalState.ON }
            .sumOf { if (it.durationMillis > 0L) it.durationMillis else parseDurationMinutes(it.duration) * 60_000L }
        val totalOffMs = allSessions.filter { it.state == IntervalState.OFF }
            .sumOf { if (it.durationMillis > 0L) it.durationMillis else parseDurationMinutes(it.duration) * 60_000L }
        val totalMotorOnMs = allSessions.filter { it.state == IntervalState.ON && it.detail.contains("Motor ON", ignoreCase = true) }
            .sumOf { if (it.durationMillis > 0L) it.durationMillis else parseDurationMinutes(it.duration) * 60_000L }
        // Total Motor OFF = standby (Power ON + Motor OFF) + Mains fail (Power OFF)
        val totalMotorOffMs = ((totalOnMs - totalMotorOnMs).coerceAtLeast(0L)) + totalOffMs
        return LogRangeSummary(
            totalOn = formatDuration(totalOnMs),
            totalOff = formatDuration(totalOffMs),
            groups = filteredGroups,
            totalMotorOn = formatDuration(totalMotorOnMs),
            totalMotorOff = formatDuration(totalMotorOffMs),
        )
    }

    private fun parseDurationMinutes(text: String): Long {
        val clean = text.replace(",", "")
        val h = Regex("""(\d+)\s*h""").find(clean)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val m = Regex("""(\d+)\s*m""").find(clean)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return h * 60L + m
    }

    private fun formatMinutes(totalMinutes: Long): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours >= 100) {
            String.format(Locale.US, "%,dh %02dm", hours, minutes)
        } else {
            String.format(Locale.US, "%02dh %02dm", hours, minutes)
        }
    }

    private fun buildMetrics(latest: ParsedSmsEvent?, parseFields: List<String>): List<PowerMetric> {
        val activeFields = if (parseFields.isEmpty()) PowerLogPrefs.defaultParseFields else parseFields
        return activeFields.map { field ->
            when (field) {
                "Voltage" -> PowerMetric("VOLTAGE", latest?.voltage ?: "—")
                "Current" -> PowerMetric("CURRENT", latest?.current ?: "—")
                "Motor" -> {
                    val text = when (latest?.motorOn) {
                        true -> "Running"
                        false -> "Stopped"
                        null -> "—"
                    }
                    PowerMetric("MOTOR", text, showActiveDot = latest?.motorOn == true)
                }
                "Trip" -> PowerMetric("TRIP", latest?.trip ?: "—")
                "Mode" -> PowerMetric("MODE", latest?.mode ?: "—")
                "Total Run" -> PowerMetric("TOTAL RUN", latest?.totalRun ?: "—")
                else -> PowerMetric(field.uppercase(Locale.US), "—")
            }
        }
    }

    private fun buildSegmentDetail(event: ParsedSmsEvent): String {
        if (event.powerState == IntervalState.OFF) {
            return if (event.trip != "Normal") "Mains fail · ${event.trip}" else "Mains fail"
        }
        val parts = buildList {
            event.voltage?.let { add(it) }
            event.current?.let { add(it) }
            when (event.motorOn) {
                true -> add("Motor ON")
                false -> add("Motor OFF")
                null -> Unit
            }
        }
        return if (parts.isEmpty()) "Power back" else parts.joinToString(" · ")
    }

    private fun buildRangeSummary(
        segments: List<RawSegment>,
        nowMillis: Long,
        keyPrefix: String,
    ): LogRangeSummary {
        val totalOnMs = segments.filter { it.state == IntervalState.ON }
            .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
        val totalOffMs = segments.filter { it.state == IntervalState.OFF }
            .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
        val totalMotorOnMs = segments.filter { it.state == IntervalState.ON && it.motorOn == true }
            .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
        // Total Motor OFF = standby (Power ON + Motor OFF) + Mains fail (Power OFF)
        val totalMotorOffMs = ((totalOnMs - totalMotorOnMs).coerceAtLeast(0L)) + totalOffMs

        val grouped = segments
            .asReversed()
            .groupBy { startOfDayMillis(it.startMillis) }
            .toSortedMap(compareByDescending { it })

        val groups = grouped.map { (dayStart, daySegments) ->
            val onMs = daySegments.filter { it.state == IntervalState.ON }
                .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
            val offMs = daySegments.filter { it.state == IntervalState.OFF }
                .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
            val mOnMs = daySegments.filter { it.state == IntervalState.ON && it.motorOn == true }
                .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
            val mOffMs = ((onMs - mOnMs).coerceAtLeast(0L)) + offMs
            LogDayGroup(
                dateHeader = formatDayHeader(dayStart, nowMillis),
                summary = "ON ${formatDuration(mOnMs)} · OFF ${formatDuration(mOffMs)}",
                dayStartMillis = dayStart,
                sessions = daySegments.mapIndexed { idx, seg ->
                    seg.toInterval("${keyPrefix}_${dayStart}_$idx", includeDateInDetail = false)
                },
            )
        }

        return LogRangeSummary(
            totalOn = formatDuration(totalOnMs),
            totalOff = formatDuration(totalOffMs),
            groups = groups,
            totalMotorOn = formatDuration(totalMotorOnMs),
            totalMotorOff = formatDuration(totalMotorOffMs),
        )
    }

    private fun buildLifeSummary(
        segments: List<RawSegment>,
        keyPrefix: String,
    ): LogRangeSummary {
        val totalOnMs = segments.filter { it.state == IntervalState.ON }
            .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
        val totalOffMs = segments.filter { it.state == IntervalState.OFF }
            .sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }

        val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
        val shortDateFmt = SimpleDateFormat("dd MMM", Locale.US)
        val byMonth = segments.groupBy { seg ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = seg.startMillis
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        }.toSortedMap(compareByDescending { it })

        val groups = byMonth.map { (monthStart, monthSegs) ->
            val onSegs = monthSegs.filter { it.state == IntervalState.ON }
            val offSegs = monthSegs.filter { it.state == IntervalState.OFF }
            val onMs = onSegs.sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
            val offMs = offSegs.sumOf { (it.endMillis - it.startMillis).coerceAtLeast(0L) }
            val firstDate = shortDateFmt.format(Date(monthSegs.minOf { it.startMillis }))
            val lastDate = shortDateFmt.format(Date(monthSegs.maxOf { it.endMillis }))
            LogDayGroup(
                dateHeader = monthFmt.format(Date(monthStart)).uppercase(Locale.US),
                summary = "ON ${formatDuration(onMs)} · OFF ${formatDuration(offMs)}",
                sessions = listOf(
                    PowerInterval(
                        id = "${keyPrefix}_${monthStart}_on",
                        state = IntervalState.ON,
                        startTime = firstDate,
                        endTime = lastDate,
                        duration = formatDuration(onMs),
                        detail = "${onSegs.size} ON sessions",
                    ),
                    PowerInterval(
                        id = "${keyPrefix}_${monthStart}_off",
                        state = IntervalState.OFF,
                        startTime = firstDate,
                        endTime = lastDate,
                        duration = formatDuration(offMs),
                        detail = "${offSegs.size} interruptions",
                    ),
                ),
            )
        }

        return LogRangeSummary(
            totalOn = formatDuration(totalOnMs),
            totalOff = formatDuration(totalOffMs),
            groups = groups,
        )
    }

    private fun RawSegment.toInterval(id: String, includeDateInDetail: Boolean): PowerInterval {
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
        val dayFmt = SimpleDateFormat("dd MMM", Locale.US)
        val fullDetail = if (includeDateInDetail) "${dayFmt.format(Date(startMillis))} · $detail" else detail
        val durMs = (endMillis - startMillis).coerceAtLeast(0L)
        val key = if (state == IntervalState.ON && motorOn == true) {
            "MOTOR_$startMillis"
        } else {
            "SEG_${state.name}_$startMillis"
        }
        return PowerInterval(
            id = id,
            state = state,
            startTime = timeFmt.format(Date(startMillis)),
            endTime = if (isOngoing) "Now" else timeFmt.format(Date(endMillis)),
            duration = formatDuration(durMs),
            detail = fullDetail,
            dayStartMillis = startOfDayMillis(startMillis),
            durationMillis = durMs,
            startMillis = startMillis,
            sessionKey = key,
        )
    }

    private fun splitSegmentByMidnight(seg: RawSegment): List<RawSegment> {
        val result = mutableListOf<RawSegment>()
        var cursor = seg.startMillis
        while (cursor < seg.endMillis) {
            val nextMidnight = nextMidnightMillis(cursor)
            val chunkEnd = minOf(nextMidnight, seg.endMillis)
            val isLastChunk = chunkEnd == seg.endMillis
            result += RawSegment(
                state = seg.state,
                startMillis = cursor,
                endMillis = chunkEnd,
                isOngoing = seg.isOngoing && isLastChunk,
                detail = seg.detail,
                motorOn = seg.motorOn,
            )
            cursor = chunkEnd
        }
        return result
    }

    fun formatDuration(millis: Long): String {
        val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(millis.coerceAtLeast(0L))
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours >= 100) {
            String.format(Locale.US, "%,dh %02dm", hours, minutes)
        } else {
            String.format(Locale.US, "%02dh %02dm", hours, minutes)
        }
    }

    private fun startOfDayMillis(millis: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun nextMidnightMillis(millis: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = startOfDayMillis(millis)
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis

    private fun daysAgoStartMillis(nowMillis: Long, daysAgo: Int): Long =
        Calendar.getInstance().apply {
            timeInMillis = startOfDayMillis(nowMillis)
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }.timeInMillis

    private fun isSameDay(a: Long, b: Long): Boolean = startOfDayMillis(a) == startOfDayMillis(b)

    private fun formatDayHeader(dayStartMillis: Long, nowMillis: Long): String {
        val dayFmt = SimpleDateFormat("dd MMM", Locale.US)
        val label = dayFmt.format(Date(dayStartMillis)).uppercase(Locale.US)
        return when {
            isSameDay(dayStartMillis, nowMillis) -> "TODAY · $label"
            isSameDay(dayStartMillis, daysAgoStartMillis(nowMillis, 1)) -> "YESTERDAY · $label"
            else -> label
        }
    }
}
