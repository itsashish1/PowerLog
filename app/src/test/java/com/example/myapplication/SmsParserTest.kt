package com.example.myapplication

import com.example.myapplication.powerlog.IntervalState
import com.example.myapplication.powerlog.LogRange
import com.example.myapplication.powerlog.SmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SmsParserTest {

    private fun timeToday(hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 25)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun ignoresPersonalChatReplyFromSameNumber() {
        val parsed = SmsParser.parse(
            id = "chat1",
            sender = "+919999900001",
            timestampMillis = timeToday(9, 42),
            body = "1min",
        )
        assertNull(parsed)
    }

    @Test
    fun parsesAllFourGSMEcoFormatsAndSplitsRecentIntervalsAndLogs() {
        val events = listOfNotNull(
            SmsParser.parse(
                "1", "+919999900001", timeToday(8, 0),
                "MAINS FAIL\nMOTOR : OFF\nMODE : AUTO\nSMS :+919999900002\nSD TIMER:\n00 sec",
            ),
            SmsParser.parse(
                "2", "+919999900001", timeToday(8, 30),
                "POWER BACK\nMOTOR : OFF\nVOLTAGE : 220V\nMODE : AUTO\nMODEL = 4G GSM ECO\n1PC\nTOTAL RUN : 00 min",
            ),
            SmsParser.parse(
                "3", "+919999900001", timeToday(9, 0),
                "MOTOR : ON\nCURRENT : 16.0A\nVOLTAGE : 211V\nMODE : AUTO\nCALL :+919999900001",
            ),
            SmsParser.parse(
                "4", "+919999900001", timeToday(9, 45),
                "MOTOR : OFF\nVOLTAGE : 205V\nMODE : AUTO\nCALL :+919999900001",
            ),
            SmsParser.parse(
                "5", "+919999900001", timeToday(10, 15),
                "POWER BACK\nMOTOR : ON\nCURRENT : 14.7A\nVOLTAGE : 194V\nMODE : AUTO",
            ),
        )

        assertEquals(5, events.size)

        val now = timeToday(11, 0)
        val computed = SmsParser.computePowerLog(
            events = events,
            configuredNumber = "9999900001",
            parseFields = listOf("Voltage", "Current", "Motor", "Trip"),
            splitAtMidnight = true,
            nowMillis = now,
        )

        // Hero motor ON duration is current continuous Motor ON (10:15 to 11:00 = 00h 45m)
        assertTrue(computed.home.isPowerOn)
        assertTrue(computed.home.isMotorOn)
        assertEquals("00h 45m", computed.home.heroDuration)
        // Today's Motor ON = 01h 30m (09:00-09:45 + 10:15-11:00), Motor OFF = 01h 30m (08:00-09:00 + 09:45-10:15)
        assertEquals("01h 30m", computed.home.todayOnDuration)
        assertEquals("01h 30m", computed.home.offDuration)
        // Power totals remain exact: ON 02h 30m, OFF 00h 30m
        assertEquals("02h 30m", computed.home.todayPowerOnDuration)
        assertEquals("00h 30m", computed.home.todayPowerOffDuration)

        // Recent intervals must reflect the latest 3 distinct transitions (not stay collapsed into 1!)
        val recent = computed.home.recentIntervals
        assertEquals(3, recent.size)
        assertEquals("00h 45m", recent[0].duration) // 10:15 - Now (11:00)
        assertTrue(recent[0].detail.contains("194 V"))
        assertTrue(recent[0].detail.contains("Motor ON"))

        assertEquals("00h 30m", recent[1].duration) // 09:45 - 10:15
        assertTrue(recent[1].detail.contains("205 V"))
        assertTrue(recent[1].detail.contains("Motor OFF"))

        assertEquals("00h 45m", recent[2].duration) // 09:00 - 09:45
        assertTrue(recent[2].detail.contains("211 V"))
        assertTrue(recent[2].detail.contains("Motor ON"))

        // Day log totals must match continuous power ON (02h 30m) and OFF (00h 30m)
        val dayLog = computed.summaries[LogRange.Day]
        assertNotNull(dayLog)
        assertEquals("02h 30m", dayLog!!.totalOn)
        assertEquals("00h 30m", dayLog.totalOff)
        assertEquals(5, dayLog.groups.first().sessions.size)
        assertEquals(IntervalState.ON, dayLog.groups.first().sessions.first().state)
        assertEquals(IntervalState.OFF, dayLog.groups.first().sessions.last().state)

        // Daily graph point must match exactly: ON 150m, OFF 30m, Motor ON 90m (09:00-09:45 + 10:15-11:00)
        assertEquals(1, computed.dailyPoints.size)
        val point = computed.dailyPoints.first()
        assertEquals(150L * 60_000L, point.powerOnMillis)
        assertEquals(30L * 60_000L, point.powerOffMillis)
        assertEquals(90L * 60_000L, point.motorOnMillis)
        assertEquals(5, point.sessionCount)
    }

    @Test
    fun matchesIndianPhoneNumbersAcrossFormats() {
        assertTrue(SmsParser.phoneNumbersMatch("+919999900001", "9999900001"))
        assertTrue(SmsParser.phoneNumbersMatch("09999900001", "+91 99999 00001"))
        assertEquals("9999900001", SmsParser.normalizePhoneKey("+91-99999-00001"))
    }

    @Test
    fun excludesDataOnOrBeforeDec20AndKeepsFromDec21() {
        val dec20 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 23, 59, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec21 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 21, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val events = listOfNotNull(
            SmsParser.parse("old", "+919999900001", dec20, "MAINS FAIL\nMOTOR : OFF\nMODE : AUTO"),
            SmsParser.parse("new", "+919999900001", dec21, "POWER BACK\nMOTOR : OFF\nVOLTAGE : 215V\nMODE : AUTO"),
        )

        val computed = SmsParser.computePowerLog(
            events = events,
            configuredNumber = "9999900001",
            parseFields = listOf("Voltage", "Current", "Motor", "Trip"),
            splitAtMidnight = true,
            nowMillis = dec21 + 60 * 60 * 1000L,
        )

        assertEquals(1, computed.eventCount)
        assertTrue(computed.home.isPowerOn)
        assertEquals(false, computed.home.isMotorOn)
        assertEquals("00h 00m", computed.home.todayPowerOffDuration)
        assertEquals("01h 00m", computed.home.offDuration)
    }

    @Test
    fun verifiesOnAndOffAreNeverSwappedOnMainsFailDay() {
        val events = listOfNotNull(
            // Power back previous evening so 25 Dec starts ON at 00:00
            SmsParser.parse(
                "prev", "+919999900003",
                Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 24, 20, 13, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis,
                "POWER BACK\nMOTOR : OFF\nVOLTAGE : 210V\nMODE : AUTO",
            ),
            SmsParser.parse("e1", "+919999900003", timeToday(9, 3), "MAINS FAIL\nMOTOR : OFF\nMODE : AUTO"),
            SmsParser.parse("e2", "+919999900003", timeToday(9, 13), "POWER BACK\nMOTOR : OFF\nVOLTAGE : 212V\nMODE : AUTO"),
            SmsParser.parse("e3", "+919999900003", timeToday(10, 23), "MAINS FAIL\nMOTOR : OFF\nMODE : AUTO"),
            SmsParser.parse("e4", "+919999900003", timeToday(10, 25), "POWER BACK\nMOTOR : OFF\nVOLTAGE : 215V\nMODE : AUTO"),
            SmsParser.parse("e5", "+919999900003", timeToday(11, 14), "MAINS FAIL\nMOTOR : OFF\nMODE : AUTO"),
            SmsParser.parse("e6", "+919999900003", timeToday(11, 35), "POWER BACK\nMOTOR : ON\nCURRENT : 16.0A\nVOLTAGE : 190V\nMODE : AUTO"),
            SmsParser.parse("e7", "+919999900003", timeToday(12, 10), "MAINS FAIL\nMOTOR : OFF\nMODE : AUTO"),
            // Duplicate retry 35s later must not split OFF segment
            SmsParser.parse("e8", "+919999900003", timeToday(12, 10) + 35_000L, "MAINS FAIL\nMOTOR : OFF\nMODE : AUTO"),
        )

        val now = timeToday(12, 33)
        val computed = SmsParser.computePowerLog(
            events = events,
            configuredNumber = "9999900003",
            parseFields = listOf("Voltage", "Current", "Motor", "Trip"),
            splitAtMidnight = true,
            nowMillis = now,
        )

        // Current power is OFF & motor is OFF since 12:10 = 00h 23m
        assertEquals(false, computed.home.isPowerOn)
        assertEquals(false, computed.home.isMotorOn)
        assertEquals("00h 23m", computed.home.heroDuration)
        // Today's Motor totals: Motor ON = 35m (11:35->12:10), Motor OFF = 12h33m - 35m = 11h58m
        assertEquals("00h 35m", computed.home.todayOnDuration)
        assertEquals("11h 58m", computed.home.offDuration)
        assertEquals("11h 37m", computed.home.todayPowerOnDuration)
        assertEquals("00h 56m", computed.home.todayPowerOffDuration)
        assertEquals("11h 37m", computed.summaries[LogRange.Day]!!.totalOn)
        assertEquals("00h 56m", computed.summaries[LogRange.Day]!!.totalOff)

        // Filtered single-day summary must match Day total exactly
        val filtered = SmsParser.filterSummaryByDate(
            computed.summaries[LogRange.Life]!!,
            com.example.myapplication.powerlog.DateFilter(timeToday(0, 0), timeToday(0, 0)),
        )
        assertEquals("11h 37m", filtered.totalOn)
        assertEquals("00h 56m", filtered.totalOff)

        // Exact minute telescoping guarantee: sum(row durations) == TOTAL ON / TOTAL OFF with ZERO drift
        val allDaySessions = computed.summaries[LogRange.Day]!!.groups.flatMap { it.sessions }
        val sumOnMin = allDaySessions.filter { it.state == IntervalState.ON }.sumOf { it.durationMillis / 60_000L }
        val sumOffMin = allDaySessions.filter { it.state == IntervalState.OFF }.sumOf { it.durationMillis / 60_000L }
        assertEquals(11L * 60L + 37L, sumOnMin)
        assertEquals(56L, sumOffMin)
        // Motor ON + total Motor OFF (standby + mains fail) == full elapsed day (12h 33m)
        assertEquals("00h 35m", computed.summaries[LogRange.Day]!!.totalMotorOn)
        assertEquals("11h 58m", computed.summaries[LogRange.Day]!!.totalMotorOff)
    }
}
