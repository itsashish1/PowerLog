package com.example.myapplication.powerlog

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class HisabViewMode(val label: String) {
    ByDay("By Day"),
    ByPerson("By Person"),
}

enum class BalanceStatus {
    DUE,
    SETTLED,
    ADVANCE,
}

@Immutable
data class BalanceResult(
    val totalBill: Double,
    val totalPaid: Double,
    val balance: Double, // totalBill - totalPaid
    val status: BalanceStatus,
    val label: String,   // "Baaki ₹150", "Settled", "Advance ₹40"
)

@Immutable
data class HisabSessionItem(
    val sessionKey: String,
    val startMillis: Long,
    val dayStartMillis: Long,
    val dateHeader: String,
    val startTime: String,
    val endTime: String,
    val durationMinutes: Long,
    val durationLabel: String,
    val ratePerHour: Double,
    val amount: Double,
    val person: Person?,
    val detail: String,
)

@Immutable
data class HisabDayGroup(
    val dayStartMillis: Long,
    val dateHeader: String,
    val totalMinutes: Long,
    val totalAmount: Double,
    val sessions: List<HisabSessionItem>,
)

@Immutable
data class HisabPersonSummary(
    val person: Person?,
    val displayName: String,
    val isSelf: Boolean,
    val totalMinutes: Long,
    val totalAmount: Double,
    val totalPaid: Double,
    val balanceResult: BalanceResult,
    val sessionCount: Int,
    val sessions: List<HisabSessionItem>,
)

@Immutable
data class KhataTimelineEntry(
    val id: String,
    val timestampMs: Long,
    val dateLabel: String,
    val description: String,
    val amountLabel: String,
    val isPayment: Boolean,
    val paymentRecord: PaymentRecord? = null,
)

@Immutable
data class PersonKhataState(
    val person: Person,
    val totalMinutes: Long,
    val balance: BalanceResult,
    val timeline: List<KhataTimelineEntry>,
)

@Immutable
data class HisabSnapshot(
    val totalMinutes: Long = 0L,
    val totalAmount: Double = 0.0,
    val assignedAmount: Double = 0.0,
    val unassignedAmount: Double = 0.0,
    val totalPaid: Double = 0.0,
    val totalDue: Double = 0.0,
    val dayGroups: List<HisabDayGroup> = emptyList(),
    val personSummaries: List<HisabPersonSummary> = emptyList(),
    val allSessions: List<HisabSessionItem> = emptyList(),
)

/**
 * Pure, testable billing + Khatabook payment ledger engine.
 * - Strict date-based Rate History (past sessions never change).
 * - Exact Balance calculation: balance = totalBill - totalPaid.
 */
object HisabCalculator {

    const val DEFAULT_RATE_PER_HOUR = 30.0
    private const val EPSILON = 0.005

    fun getRateForTimestamp(
        timestampMs: Long,
        rateHistoryDesc: List<RateEntry>,
    ): Double {
        val sortedDesc = rateHistoryDesc.sortedWith(
            compareByDescending<RateEntry> { it.effectiveFromMs }
                .thenByDescending { it.id },
        )
        return sortedDesc.firstOrNull { it.effectiveFromMs <= timestampMs }?.ratePerHour
            ?: DEFAULT_RATE_PER_HOUR
    }

    fun calculateAmount(
        durationMinutes: Long,
        ratePerHour: Double,
        isSelf: Boolean,
    ): Double {
        if (isSelf || durationMinutes <= 0L) return 0.0
        return (durationMinutes / 60.0) * ratePerHour
    }

    fun calculateBalance(totalBill: Double, totalPaid: Double): BalanceResult {
        val raw = ((totalBill - totalPaid) * 100.0).roundToLong() / 100.0
        return when {
            raw > EPSILON -> BalanceResult(
                totalBill = totalBill,
                totalPaid = totalPaid,
                balance = raw,
                status = BalanceStatus.DUE,
                label = "Baaki ${formatInr(raw)}",
            )
            raw < -EPSILON -> BalanceResult(
                totalBill = totalBill,
                totalPaid = totalPaid,
                balance = raw,
                status = BalanceStatus.ADVANCE,
                label = "Advance ${formatInr(abs(raw))}",
            )
            else -> BalanceResult(
                totalBill = totalBill,
                totalPaid = totalPaid,
                balance = 0.0,
                status = BalanceStatus.SETTLED,
                label = "Settled",
            )
        }
    }

    fun formatInr(amount: Double): String {
        val roundedCents = (amount * 100.0).roundToLong()
        val absCents = abs(roundedCents)
        val rupees = absCents / 100L
        val paise = absCents % 100L
        val sign = if (roundedCents < 0L) "-" else ""
        return if (paise == 0L) {
            "${sign}₹$rupees"
        } else {
            String.format(Locale.US, "%s₹%d.%02d", sign, rupees, paise)
        }
    }

    fun formatDurationMinutes(totalMinutes: Long): String {
        val safe = totalMinutes.coerceAtLeast(0L)
        val h = safe / 60L
        val m = safe % 60L
        return if (h >= 100L) {
            String.format(Locale.US, "%,dh %02dm", h, m)
        } else {
            String.format(Locale.US, "%02dh %02dm", h, m)
        }
    }

    fun formatRateLabel(ratePerHour: Double): String = "${formatInr(ratePerHour)}/hr"

    fun buildSnapshot(
        motorOnIntervals: List<PowerInterval>,
        people: List<Person>,
        assignments: Map<String, Long?>,
        rateHistoryDesc: List<RateEntry>,
        payments: List<PaymentRecord> = emptyList(),
        rangeHeaderByDay: Map<Long, String> = emptyMap(),
    ): HisabSnapshot {
        val peopleById = people.associateBy { it.id }
        val paymentsByPerson = payments.groupBy { it.personId }
        val dayFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

        val items = motorOnIntervals
            .sortedByDescending { it.startMillis }
            .map { interval ->
                val key = interval.sessionKey.ifBlank { "MOTOR_${interval.startMillis}" }
                val assignedId = assignments[key]
                val person = assignedId?.let { peopleById[it] }
                val rate = getRateForTimestamp(interval.startMillis, rateHistoryDesc)
                val minutes = (interval.durationMillis / 60_000L).coerceAtLeast(0L)
                val amount = calculateAmount(minutes, rate, isSelf = person?.isSelf == true)
                val header = rangeHeaderByDay[interval.dayStartMillis]
                    ?: dayFmt.format(Date(interval.dayStartMillis)).uppercase(Locale.US)
                HisabSessionItem(
                    sessionKey = key,
                    startMillis = interval.startMillis,
                    dayStartMillis = interval.dayStartMillis,
                    dateHeader = header,
                    startTime = interval.startTime,
                    endTime = interval.endTime,
                    durationMinutes = minutes,
                    durationLabel = formatDurationMinutes(minutes),
                    ratePerHour = rate,
                    amount = amount,
                    person = person,
                    detail = interval.detail,
                )
            }

        val totalMin = items.sumOf { it.durationMinutes }
        val totalAmt = items.sumOf { it.amount }
        val assignedAmt = items.filter { it.person != null }.sumOf { it.amount }
        val unassignedAmt = items.filter { it.person == null }.sumOf { it.amount }

        val dayGroups = items
            .groupBy { it.dayStartMillis }
            .toSortedMap(compareByDescending { it })
            .map { (dayStart, dayItems) ->
                HisabDayGroup(
                    dayStartMillis = dayStart,
                    dateHeader = dayItems.first().dateHeader,
                    totalMinutes = dayItems.sumOf { it.durationMinutes },
                    totalAmount = dayItems.sumOf { it.amount },
                    sessions = dayItems,
                )
            }

        val itemsByPerson = items.filter { it.person != null }.groupBy { it.person!!.id }

        // Include every person who has either sessions in this range OR any payment recorded
        val relevantPersonIds = (itemsByPerson.keys + paymentsByPerson.keys).distinct()
        val assignedGroups = relevantPersonIds
            .mapNotNull { pid -> peopleById[pid] }
            .map { person ->
                val personItems = itemsByPerson[person.id].orEmpty()
                val personPaid = paymentsByPerson[person.id].orEmpty().sumOf { it.amount }
                val personBill = personItems.sumOf { it.amount }
                HisabPersonSummary(
                    person = person,
                    displayName = person.name,
                    isSelf = person.isSelf,
                    totalMinutes = personItems.sumOf { it.durationMinutes },
                    totalAmount = personBill,
                    totalPaid = personPaid,
                    balanceResult = calculateBalance(personBill, personPaid),
                    sessionCount = personItems.size,
                    sessions = personItems,
                )
            }
            .sortedWith(
                compareBy<HisabPersonSummary> { it.isSelf }
                    .thenByDescending { it.balanceResult.balance }
                    .thenBy { it.displayName.lowercase(Locale.US) },
            )

        val totalPaidAll = assignedGroups.sumOf { it.totalPaid }
        val totalDueAll = assignedGroups
            .filter { it.balanceResult.status == BalanceStatus.DUE }
            .sumOf { it.balanceResult.balance }

        val unassignedItems = items.filter { it.person == null }
        val personSummaries = if (unassignedItems.isNotEmpty()) {
            val unBill = unassignedItems.sumOf { it.amount }
            assignedGroups + HisabPersonSummary(
                person = null,
                displayName = "Unassigned",
                isSelf = false,
                totalMinutes = unassignedItems.sumOf { it.durationMinutes },
                totalAmount = unBill,
                totalPaid = 0.0,
                balanceResult = calculateBalance(unBill, 0.0),
                sessionCount = unassignedItems.size,
                sessions = unassignedItems,
            )
        } else {
            assignedGroups
        }

        return HisabSnapshot(
            totalMinutes = totalMin,
            totalAmount = totalAmt,
            assignedAmount = assignedAmt,
            unassignedAmount = unassignedAmt,
            totalPaid = totalPaidAll,
            totalDue = totalDueAll,
            dayGroups = dayGroups,
            personSummaries = personSummaries,
            allSessions = items,
        )
    }

    /**
     * Builds a complete Khatabook-style chronological ledger for one person across ALL
     * their assigned Motor ON sessions and ALL their recorded payments (newest first).
     */
    fun buildPersonKhata(
        person: Person,
        allMotorOnIntervals: List<PowerInterval>,
        assignments: Map<String, Long?>,
        rateHistoryDesc: List<RateEntry>,
        allPayments: List<PaymentRecord>,
    ): PersonKhataState {
        val shortDateFmt = SimpleDateFormat("dd MMM", Locale.US)

        val personSessions = allMotorOnIntervals
            .filter { interval ->
                val key = interval.sessionKey.ifBlank { "MOTOR_${interval.startMillis}" }
                assignments[key] == person.id
            }
            .map { interval ->
                val key = interval.sessionKey.ifBlank { "MOTOR_${interval.startMillis}" }
                val rate = getRateForTimestamp(interval.startMillis, rateHistoryDesc)
                val minutes = (interval.durationMillis / 60_000L).coerceAtLeast(0L)
                val amount = calculateAmount(minutes, rate, isSelf = person.isSelf)
                val dateLabel = shortDateFmt.format(Date(interval.startMillis))
                Triple(
                    minutes,
                    amount,
                    KhataTimelineEntry(
                        id = "bill_$key",
                        timestampMs = interval.startMillis,
                        dateLabel = dateLabel,
                        description = "$dateLabel · ${formatDurationMinutes(minutes)} @ ${formatRateLabel(rate)}",
                        amountLabel = if (person.isSelf) "₹0" else "+${formatInr(amount)}",
                        isPayment = false,
                    ),
                )
            }

        val personPayments = allPayments.filter { it.personId == person.id }
        val paymentEntries = personPayments.map { pay ->
            val dateLabel = shortDateFmt.format(Date(pay.paidAtMs))
            val notePart = if (pay.note.isNotBlank()) " · ${pay.note}" else ""
            KhataTimelineEntry(
                id = "pay_${pay.id}",
                timestampMs = pay.paidAtMs,
                dateLabel = dateLabel,
                description = "$dateLabel · Paid (${pay.method})$notePart",
                amountLabel = "-${formatInr(pay.amount)}",
                isPayment = true,
                paymentRecord = pay,
            )
        }

        val totalMinutes = personSessions.sumOf { it.first }
        val totalBill = personSessions.sumOf { it.second }
        val totalPaid = personPayments.sumOf { it.amount }
        val balance = calculateBalance(totalBill, totalPaid)

        val timeline = (personSessions.map { it.third } + paymentEntries)
            .sortedByDescending { it.timestampMs }

        return PersonKhataState(
            person = person,
            totalMinutes = totalMinutes,
            balance = balance,
            timeline = timeline,
        )
    }

    fun buildKhataShareText(khata: PersonKhataState): String = buildString {
        appendLine("${khata.person.name} · Bill: ${formatInr(khata.balance.totalBill)} · Paid: ${formatInr(khata.balance.totalPaid)} · ${khata.balance.label}")
        appendLine("Motor ON: ${formatDurationMinutes(khata.totalMinutes)}")
        if (khata.timeline.isNotEmpty()) {
            appendLine()
            khata.timeline.forEach { entry ->
                appendLine("• ${entry.description}  ${entry.amountLabel}")
            }
        }
    }.trim()

    fun buildPersonKeepNote(summary: HisabPersonSummary, rangeLabel: String): String = buildString {
        appendLine("${summary.displayName} · Bill: ${formatInr(summary.totalAmount)} · Paid: ${formatInr(summary.totalPaid)} · ${summary.balanceResult.label}")
        appendLine("Period: $rangeLabel · Motor ON: ${formatDurationMinutes(summary.totalMinutes)} (${summary.sessionCount} sessions)")
        appendLine()
        summary.sessions.forEach { s ->
            val amt = if (summary.isSelf) "₹0" else formatInr(s.amount)
            appendLine("• ${s.dateHeader} | ${s.startTime}–${s.endTime} (${s.durationLabel}) @ ${formatRateLabel(s.ratePerHour)} = $amt")
        }
    }.trim()
}
