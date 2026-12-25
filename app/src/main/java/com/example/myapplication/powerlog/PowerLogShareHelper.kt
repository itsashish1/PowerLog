package com.example.myapplication.powerlog

import android.content.Context
import android.content.Intent

object PowerLogShareHelper {

    fun buildCsv(
        range: LogRange,
        summary: LogRangeSummary,
        people: List<Person> = emptyList(),
        assignments: Map<String, Long?> = emptyMap(),
        rateHistoryDesc: List<RateEntry> = emptyList(),
    ): String = buildString {
        val peopleById = people.associateBy { it.id }
        appendLine("Range,Date,State,Start,End,Duration,Detail,Person,Rate_Per_Hr,Amount_INR")
        summary.groups.forEach { group ->
            group.sessions.forEach { s ->
                val date = group.dateHeader.replace(",", " ")
                val detail = s.detail.replace(",", " ")
                val isMotorOn = s.state == IntervalState.ON && s.detail.contains("Motor ON", ignoreCase = true)
                val person = if (isMotorOn) assignments[s.sessionKey]?.let { peopleById[it] } else null
                val personName = if (isMotorOn) (person?.name ?: "Unassigned") else ""
                val rate = if (isMotorOn) HisabCalculator.getRateForTimestamp(s.startMillis, rateHistoryDesc) else 0.0
                val minutes = s.durationMillis / 60_000L
                val amount = if (isMotorOn) {
                    HisabCalculator.calculateAmount(minutes, rate, isSelf = person?.isSelf == true)
                } else {
                    0.0
                }
                val rateCell = if (isMotorOn) HisabCalculator.formatInr(rate) else ""
                val amountCell = if (isMotorOn) HisabCalculator.formatInr(amount) else ""
                appendLine("${range.label},\"$date\",${s.state.name},${s.startTime},${s.endTime},${s.duration},\"$detail\",\"$personName\",\"$rateCell\",\"$amountCell\"")
            }
        }
    }

    fun buildHisabCsv(range: LogRange, snapshot: HisabSnapshot): String = buildString {
        appendLine("Range,Date,Start,End,Duration,Person,Rate_Per_Hr,Amount_INR")
        snapshot.allSessions.forEach { s ->
            val date = s.dateHeader.replace(",", " ")
            val personName = s.person?.name ?: "Unassigned"
            appendLine(
                "${range.label},\"$date\",${s.startTime},${s.endTime},${s.durationLabel},\"$personName\",\"${HisabCalculator.formatInr(s.ratePerHour)}\",\"${HisabCalculator.formatInr(s.amount)}\"",
            )
        }
    }

    fun shareHisabCsv(context: Context, range: LogRange, snapshot: HisabSnapshot) {
        val csv = buildHisabCsv(range, snapshot)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "PowerLog Hisab ${range.label}.csv")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        val chooser = Intent.createChooser(intent, "Export Hisab CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun buildPaymentsCsv(
        payments: List<PaymentRecord>,
        people: List<Person>,
    ): String = buildString {
        val peopleById = people.associateBy { it.id }
        val dateFmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US)
        appendLine("Date,Person,Amount_INR,Method,Note")
        payments.forEach { p ->
            val date = dateFmt.format(java.util.Date(p.paidAtMs))
            val name = (peopleById[p.personId]?.name ?: "Unknown").replace(",", " ")
            val note = p.note.replace(",", " ").replace("\n", " ")
            val amt = HisabCalculator.formatInr(p.amount)
            appendLine("\"$date\",\"$name\",\"$amt\",${p.method},\"$note\"")
        }
    }

    fun shareBackupJson(context: Context, json: String, fileName: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            putExtra(Intent.EXTRA_TEXT, json)
        }
        val chooser = Intent.createChooser(intent, "Save PowerLog Backup").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun sharePaymentsCsv(
        context: Context,
        payments: List<PaymentRecord>,
        people: List<Person>,
    ) {
        val csv = buildPaymentsCsv(payments, people)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "PowerLog Payments.csv")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        val chooser = Intent.createChooser(intent, "Export Payments CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun shareKhataToKeep(context: Context, khata: PersonKhataState) {
        val text = HisabCalculator.buildKhataShareText(khata)
        val keepIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            `package` = "com.google.android.keep"
            putExtra(Intent.EXTRA_SUBJECT, "Khata · ${khata.person.name}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(keepIntent) }.isSuccess
        if (!launched) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Khata · ${khata.person.name}")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(fallback, "Share ${khata.person.name} Khata").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(chooser) }
        }
    }

    fun sharePersonKeepNote(
        context: Context,
        summary: HisabPersonSummary,
        range: LogRange,
    ) {
        val text = HisabCalculator.buildPersonKeepNote(summary, range.label)
        val keepIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            `package` = "com.google.android.keep"
            putExtra(Intent.EXTRA_SUBJECT, "Hisab · ${summary.displayName}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(keepIntent) }.isSuccess
        if (!launched) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Hisab · ${summary.displayName}")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(fallback, "Share ${summary.displayName} Hisab").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(chooser) }
        }
    }

    fun buildKeepText(range: LogRange, summary: LogRangeSummary, smsNumber: String): String = buildString {
        appendLine("PowerLog · ${range.label} Summary")
        if (smsNumber.isNotBlank()) appendLine("Source: $smsNumber")
        appendLine("Total ON: ${summary.totalOn}")
        appendLine("Total OFF: ${summary.totalOff}")
        appendLine()
        summary.groups.forEach { group ->
            appendLine("${group.dateHeader} (${group.summary})")
            group.sessions.forEach { s ->
                appendLine("• ${s.state.name} ${s.startTime}–${s.endTime} (${s.duration}) — ${s.detail}")
            }
            appendLine()
        }
    }.trim()

    fun shareCsv(
        context: Context,
        range: LogRange,
        summary: LogRangeSummary,
        people: List<Person> = emptyList(),
        assignments: Map<String, Long?> = emptyMap(),
        rateHistoryDesc: List<RateEntry> = emptyList(),
    ) {
        val csv = buildCsv(range, summary, people, assignments, rateHistoryDesc)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "PowerLog ${range.label} Export.csv")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        val chooser = Intent.createChooser(intent, "Export CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(chooser)
        }
    }

    fun shareToGoogleKeep(context: Context, range: LogRange, summary: LogRangeSummary, smsNumber: String) {
        val text = buildKeepText(range, summary, smsNumber)
        val keepIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            `package` = "com.google.android.keep"
            putExtra(Intent.EXTRA_SUBJECT, "PowerLog ${range.label}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(keepIntent)
        }.isSuccess
        if (!launched) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "PowerLog ${range.label}")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(fallback, "Send to Google Keep").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(chooser)
            }
        }
    }
}
