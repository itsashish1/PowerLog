package com.example.myapplication

import com.example.myapplication.powerlog.BalanceStatus
import com.example.myapplication.powerlog.HisabCalculator
import com.example.myapplication.powerlog.IntervalState
import com.example.myapplication.powerlog.PaymentRecord
import com.example.myapplication.powerlog.Person
import com.example.myapplication.powerlog.PowerInterval
import com.example.myapplication.powerlog.RateEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class HisabCalculatorTest {

    private fun dayStart(day: Int): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun at(day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun defaultRate30PerHourComputesExactInr() {
        val rates = listOf(RateEntry(id = 1, effectiveFromMs = 0L, ratePerHour = 30.0, createdAtMs = 0L))

        val r90 = HisabCalculator.calculateAmount(90L, HisabCalculator.getRateForTimestamp(at(25, 9, 0), rates), isSelf = false)
        val r30 = HisabCalculator.calculateAmount(30L, HisabCalculator.getRateForTimestamp(at(25, 11, 0), rates), isSelf = false)
        val r75 = HisabCalculator.calculateAmount(75L, HisabCalculator.getRateForTimestamp(at(25, 13, 0), rates), isSelf = false)

        assertEquals(45.0, r90, 0.001)
        assertEquals(15.0, r30, 0.001)
        assertEquals(37.5, r75, 0.001)

        assertEquals("₹45", HisabCalculator.formatInr(r90))
        assertEquals("₹15", HisabCalculator.formatInr(r30))
        assertEquals("₹37.50", HisabCalculator.formatInr(r75))
    }

    @Test
    fun rateChangeAppliesOnlyFromEffectiveDateForward() {
        val day1Start = dayStart(24)
        val day2Start = dayStart(25)

        val ratesDesc = listOf(
            RateEntry(id = 2, effectiveFromMs = day2Start, ratePerHour = 40.0, createdAtMs = day2Start),
            RateEntry(id = 1, effectiveFromMs = 0L, ratePerHour = 30.0, createdAtMs = 0L),
        )

        val ramesh = Person(id = 1, name = "Ramesh", isSelf = false)
        val intervals = listOf(
            // Day 1: 60 min -> ₹30/hr = ₹30
            PowerInterval(
                id = "1",
                state = IntervalState.ON,
                startTime = "10:00 AM",
                endTime = "11:00 AM",
                duration = "01h 00m",
                detail = "210 V · 16.0 A · Motor ON",
                dayStartMillis = day1Start,
                durationMillis = 60L * 60_000L,
                startMillis = at(24, 10, 0),
                sessionKey = "MOTOR_${at(24, 10, 0)}",
            ),
            // Day 2: 90 min -> ₹40/hr = ₹60
            PowerInterval(
                id = "2",
                state = IntervalState.ON,
                startTime = "09:00 AM",
                endTime = "10:30 AM",
                duration = "01h 30m",
                detail = "215 V · 16.2 A · Motor ON",
                dayStartMillis = day2Start,
                durationMillis = 90L * 60_000L,
                startMillis = at(25, 9, 0),
                sessionKey = "MOTOR_${at(25, 9, 0)}",
            ),
        )

        val assignments = mapOf(
            intervals[0].sessionKey to ramesh.id,
            intervals[1].sessionKey to ramesh.id,
        )

        val snapshot = HisabCalculator.buildSnapshot(
            motorOnIntervals = intervals,
            people = listOf(ramesh),
            assignments = assignments,
            rateHistoryDesc = ratesDesc,
        )

        assertEquals(150L, snapshot.totalMinutes)
        assertEquals(90.0, snapshot.totalAmount, 0.001)
        assertEquals(90.0, snapshot.assignedAmount, 0.001)
        assertEquals(0.0, snapshot.unassignedAmount, 0.001)

        // Verify Day 1 stayed ₹30/hr and Day 2 used ₹40/hr
        val day2Session = snapshot.allSessions.first { it.dayStartMillis == day2Start }
        val day1Session = snapshot.allSessions.first { it.dayStartMillis == day1Start }
        assertEquals(40.0, day2Session.ratePerHour, 0.001)
        assertEquals(60.0, day2Session.amount, 0.001)
        assertEquals(30.0, day1Session.ratePerHour, 0.001)
        assertEquals(30.0, day1Session.amount, 0.001)
    }

    @Test
    fun apnaKhetSelfComputesZeroInrAndTracksMotorHours() {
        val ratesDesc = listOf(RateEntry(id = 1, effectiveFromMs = 0L, ratePerHour = 30.0, createdAtMs = 0L))
        val apnaKhet = Person(id = 1, name = "Apna Khet", isSelf = true)
        val ramesh = Person(id = 2, name = "Ramesh", isSelf = false)
        val day25 = dayStart(25)

        val s1 = PowerInterval(
            id = "s1",
            state = IntervalState.ON,
            startTime = "08:00 AM",
            endTime = "09:30 AM",
            duration = "01h 30m",
            detail = "210 V · Motor ON",
            dayStartMillis = day25,
            durationMillis = 90L * 60_000L,
            startMillis = at(25, 8, 0),
            sessionKey = "MOTOR_${at(25, 8, 0)}",
        )
        val s2 = PowerInterval(
            id = "s2",
            state = IntervalState.ON,
            startTime = "10:00 AM",
            endTime = "10:45 AM",
            duration = "00h 45m",
            detail = "212 V · Motor ON",
            dayStartMillis = day25,
            durationMillis = 45L * 60_000L,
            startMillis = at(25, 10, 0),
            sessionKey = "MOTOR_${at(25, 10, 0)}",
        )

        val snapshot = HisabCalculator.buildSnapshot(
            motorOnIntervals = listOf(s1, s2),
            people = listOf(apnaKhet, ramesh),
            assignments = mapOf(s1.sessionKey to apnaKhet.id),
            rateHistoryDesc = ratesDesc,
        )

        assertEquals(135L, snapshot.totalMinutes)
        assertEquals(22.5, snapshot.totalAmount, 0.001)
        assertEquals(0.0, snapshot.assignedAmount, 0.001)
        assertEquals(22.5, snapshot.unassignedAmount, 0.001)

        val selfSummary = snapshot.personSummaries.first { it.isSelf }
        assertEquals("Apna Khet", selfSummary.displayName)
        assertEquals(90L, selfSummary.totalMinutes)
        assertEquals(0.0, selfSummary.totalAmount, 0.001)
    }

    @Test
    fun partialPaymentShowsBaaki150() {
        val result = HisabCalculator.calculateBalance(totalBill = 250.0, totalPaid = 100.0)
        assertEquals(BalanceStatus.DUE, result.status)
        assertEquals(150.0, result.balance, 0.001)
        assertEquals("Baaki ₹150", result.label)
    }

    @Test
    fun fullPaymentShowsSettled() {
        val result = HisabCalculator.calculateBalance(totalBill = 120.0, totalPaid = 120.0)
        assertEquals(BalanceStatus.SETTLED, result.status)
        assertEquals(0.0, result.balance, 0.001)
        assertEquals("Settled", result.label)
    }

    @Test
    fun advancePaymentShowsAdvance40() {
        val result = HisabCalculator.calculateBalance(totalBill = 60.0, totalPaid = 100.0)
        assertEquals(BalanceStatus.ADVANCE, result.status)
        assertEquals(-40.0, result.balance, 0.001)
        assertEquals("Advance ₹40", result.label)
    }

    @Test
    fun multiplePaymentsSumAccuratelyInPersonKhata() {
        val ratesDesc = listOf(RateEntry(id = 1, effectiveFromMs = 0L, ratePerHour = 30.0, createdAtMs = 0L))
        val ramesh = Person(id = 1, name = "Ramesh", isSelf = false)
        val day25 = dayStart(25)
        // 5 hours @ ₹30/hr = ₹150 bill
        val session = PowerInterval(
            id = "m1",
            state = IntervalState.ON,
            startTime = "06:00 AM",
            endTime = "11:00 AM",
            duration = "05h 00m",
            detail = "210 V · Motor ON",
            dayStartMillis = day25,
            durationMillis = 300L * 60_000L,
            startMillis = at(25, 6, 0),
            sessionKey = "MOTOR_${at(25, 6, 0)}",
        )
        val payments = listOf(
            PaymentRecord(id = 1, personId = ramesh.id, amount = 40.0, paidAtMs = at(25, 11, 30), method = "Cash"),
            PaymentRecord(id = 2, personId = ramesh.id, amount = 55.5, paidAtMs = at(25, 12, 0), method = "UPI", note = "part"),
            PaymentRecord(id = 3, personId = ramesh.id, amount = 24.5, paidAtMs = at(25, 12, 30), method = "Other"),
        )
        val khata = HisabCalculator.buildPersonKhata(
            person = ramesh,
            allMotorOnIntervals = listOf(session),
            assignments = mapOf(session.sessionKey to ramesh.id),
            rateHistoryDesc = ratesDesc,
            allPayments = payments,
        )
        assertEquals(150.0, khata.balance.totalBill, 0.001)
        assertEquals(120.0, khata.balance.totalPaid, 0.001)
        assertEquals("Baaki ₹30", khata.balance.label)
        assertEquals(4, khata.timeline.size) // 1 bill + 3 payments
    }
}
