package com.example.myapplication.powerlog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.PowerLogCharcoal
import com.example.myapplication.ui.theme.PowerLogGreen
import com.example.myapplication.ui.theme.PowerLogMuted
import com.example.myapplication.ui.theme.PowerLogRed
import com.example.myapplication.ui.theme.PowerLogTheme
import com.example.myapplication.ui.theme.PowerLogWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MujiDivider = Color(0xFFECEFF3)
private val MujiMuted = Color(0xFF8C95A3)
private val DueAmber = Color(0xFFB45309)

@Composable
fun HisabScreen(
    snapshots: Map<LogRange, HisabSnapshot>,
    personKhatas: Map<Long, PersonKhataState>,
    people: List<Person>,
    currentRatePerHour: Double,
    onAssignSession: (sessionKey: String, personId: Long?) -> Unit,
    onAddPersonAndAssign: (sessionKey: String, name: String) -> Unit,
    onAddPayment: (personId: Long, amount: Double, paidAtMs: Long, method: String, note: String) -> Unit,
    onUpdatePayment: (id: Long, amount: Double, paidAtMs: Long, method: String, note: String) -> Unit,
    onDeletePayment: (id: Long) -> Unit,
    onShareKhataToKeep: (PersonKhataState) -> Unit,
    onSharePersonToKeep: (HisabPersonSummary, LogRange) -> Unit,
    onExportHisabCsv: (LogRange) -> Unit,
    onOpenRateDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedRange by remember { mutableStateOf(LogRange.Day) }
    var viewMode by remember { mutableStateOf(HisabViewMode.ByDay) }
    var pickingSession by remember { mutableStateOf<HisabSessionItem?>(null) }
    var activeKhataPersonId by remember { mutableStateOf<Long?>(null) }

    // If user opened a Person Khata detail view, render it right inside the Hisab tab
    val activeKhata = activeKhataPersonId?.let { personKhatas[it] }
    if (activeKhata != null) {
        PersonKhataView(
            khata = activeKhata,
            onBack = { activeKhataPersonId = null },
            onShare = { onShareKhataToKeep(activeKhata) },
            onAddPayment = { amt, dateMs, method, note ->
                onAddPayment(activeKhata.person.id, amt, dateMs, method, note)
            },
            onUpdatePayment = onUpdatePayment,
            onDeletePayment = onDeletePayment,
            modifier = modifier,
        )
        return
    }

    val snapshot = snapshots[selectedRange] ?: HisabSnapshot()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PowerLogWhite),
    ) {
        // Minimal top bar: "Hisab" on left, active rate on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Hisab",
                color = PowerLogCharcoal,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
            )
            Text(
                text = HisabCalculator.formatRateLabel(currentRatePerHour),
                color = PowerLogCharcoal,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(BorderStroke(1.dp, MujiDivider), RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenRateDialog)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }

        // 4-option underline period selector: Day · Week · Month · Life
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            LogRange.entries.forEach { range ->
                val isSelected = range == selectedRange
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedRange = range }
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = range.label,
                        color = if (isSelected) PowerLogCharcoal else MujiMuted,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (isSelected) PowerLogCharcoal else Color.Transparent),
                    )
                }
            }
        }
        Hairline()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            // Clean summary (no boxes): Motor ON + Total + Assigned/Unassigned + Paid/Due
            item(key = "hisab_summary") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "Motor ON: ${HisabCalculator.formatDurationMinutes(snapshot.totalMinutes)}  ·  Total: ${HisabCalculator.formatInr(snapshot.totalAmount)}",
                        color = PowerLogCharcoal,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        text = "Assigned: ${HisabCalculator.formatInr(snapshot.assignedAmount)}  ·  Unassigned: ${HisabCalculator.formatInr(snapshot.unassignedAmount)}",
                        color = MujiMuted,
                        fontSize = 12.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        text = "Paid: ${HisabCalculator.formatInr(snapshot.totalPaid)}  ·  Due: ${HisabCalculator.formatInr(snapshot.totalDue)}",
                        color = if (snapshot.totalDue > 0.0) DueAmber else PowerLogGreen,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
                Hairline()
            }

            // 2-option toggle: "By Day" | "By Person" + subtle Hisab CSV export
            item(key = "hisab_toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .border(BorderStroke(1.dp, MujiDivider), RoundedCornerShape(8.dp)),
                    ) {
                        HisabViewMode.entries.forEach { mode ->
                            val selected = mode == viewMode
                            Box(
                                modifier = Modifier
                                    .background(if (selected) PowerLogCharcoal else PowerLogWhite)
                                    .clickable { viewMode = mode }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) PowerLogWhite else MujiMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .border(BorderStroke(1.dp, MujiDivider), RoundedCornerShape(8.dp))
                            .clickable { onExportHisabCsv(selectedRange) }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = PowerLogIcons.Download,
                            contentDescription = "Export Hisab CSV",
                            tint = PowerLogCharcoal,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Hisab CSV",
                            color = PowerLogCharcoal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Hairline()
            }

            if (viewMode == HisabViewMode.ByDay) {
                if (snapshot.allSessions.isEmpty()) {
                    item(key = "hisab_empty_day") {
                        EmptyHisabMessage(selectedRange.label)
                    }
                } else {
                    snapshot.dayGroups.forEach { group ->
                        item(key = "h_day_${selectedRange}_${group.dayStartMillis}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = group.dateHeader,
                                    color = MujiMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.8.sp,
                                )
                                Text(
                                    text = "${HisabCalculator.formatDurationMinutes(group.totalMinutes)}  ·  ${HisabCalculator.formatInr(group.totalAmount)}",
                                    color = PowerLogCharcoal,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                            Hairline()
                        }
                        itemsIndexed(
                            items = group.sessions,
                            key = { _, item -> "h_item_${selectedRange}_${item.sessionKey}" },
                        ) { idx, item ->
                            HisabSessionRow(
                                item = item,
                                onChipClick = { pickingSession = item },
                            )
                            Hairline(startPadding = if (idx < group.sessions.lastIndex) 24.dp else 0.dp)
                        }
                    }
                }
            } else {
                // By Person view with Total Bill, Total Paid, and Balance (tap opens Person Khata!)
                if (snapshot.personSummaries.isEmpty()) {
                    item(key = "hisab_empty_person") {
                        EmptyHisabMessage(selectedRange.label)
                    }
                } else {
                    itemsIndexed(
                        items = snapshot.personSummaries,
                        key = { _, p -> "h_person_${selectedRange}_${p.person?.id ?: -1L}" },
                    ) { idx, summary ->
                        HisabPersonRow(
                            summary = summary,
                            onClick = {
                                if (summary.person != null) {
                                    activeKhataPersonId = summary.person.id
                                } else {
                                    onSharePersonToKeep(summary, selectedRange)
                                }
                            },
                        )
                        Hairline(startPadding = if (idx < snapshot.personSummaries.lastIndex) 24.dp else 0.dp)
                    }
                }
            }
        }
    }

    pickingSession?.let { session ->
        NamePickerDialog(
            session = session,
            people = people,
            onDismiss = { pickingSession = null },
            onSelectPerson = { personId ->
                onAssignSession(session.sessionKey, personId)
                pickingSession = null
            },
            onAddAndAssign = { newName ->
                onAddPersonAndAssign(session.sessionKey, newName)
                pickingSession = null
            },
            onClear = {
                onAssignSession(session.sessionKey, null)
                pickingSession = null
            },
        )
    }
}

@Composable
private fun PersonKhataView(
    khata: PersonKhataState,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onAddPayment: (amount: Double, paidAtMs: Long, method: String, note: String) -> Unit,
    onUpdatePayment: (id: Long, amount: Double, paidAtMs: Long, method: String, note: String) -> Unit,
    onDeletePayment: (id: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddPaymentDialog by remember { mutableStateOf(false) }
    var editingPayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var confirmDeletePayment by remember { mutableStateOf<PaymentRecord?>(null) }

    val balanceColor = when (khata.balance.status) {
        BalanceStatus.DUE -> DueAmber
        BalanceStatus.SETTLED, BalanceStatus.ADVANCE -> PowerLogGreen
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PowerLogWhite),
    ) {
        // Header: Back arrow + Person name + Share button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PowerLogIcons.ArrowBack,
                    contentDescription = "Back",
                    tint = PowerLogCharcoal,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = khata.person.name,
                    color = PowerLogCharcoal,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (khata.person.isSelf) {
                        "Apna Khet · ${HisabCalculator.formatDurationMinutes(khata.totalMinutes)}"
                    } else {
                        "Motor ON ${HisabCalculator.formatDurationMinutes(khata.totalMinutes)}"
                    },
                    color = MujiMuted,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(BorderStroke(1.dp, MujiDivider), RoundedCornerShape(999.dp))
                    .clickable(onClick = onShare)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = PowerLogIcons.Share,
                    contentDescription = "Share Khata",
                    tint = PowerLogCharcoal,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "Share",
                    color = PowerLogCharcoal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Hairline()

        // 3-column hairline summary: Bill | Paid | Baaki / Advance
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            KhataSummaryCol(
                label = "BILL",
                value = HisabCalculator.formatInr(khata.balance.totalBill),
                valueColor = PowerLogCharcoal,
                modifier = Modifier.weight(1f),
            )
            VerticalDivider(modifier = Modifier.fillMaxHeight(), thickness = 1.dp, color = MujiDivider)
            KhataSummaryCol(
                label = "PAID",
                value = HisabCalculator.formatInr(khata.balance.totalPaid),
                valueColor = PowerLogGreen,
                modifier = Modifier.weight(1f),
            )
            VerticalDivider(modifier = Modifier.fillMaxHeight(), thickness = 1.dp, color = MujiDivider)
            KhataSummaryCol(
                label = when (khata.balance.status) {
                    BalanceStatus.DUE -> "BAAKI"
                    BalanceStatus.ADVANCE -> "ADVANCE"
                    BalanceStatus.SETTLED -> "STATUS"
                },
                value = when (khata.balance.status) {
                    BalanceStatus.DUE -> HisabCalculator.formatInr(khata.balance.balance)
                    BalanceStatus.ADVANCE -> HisabCalculator.formatInr(kotlin.math.abs(khata.balance.balance))
                    BalanceStatus.SETTLED -> "Settled"
                },
                valueColor = balanceColor,
                modifier = Modifier.weight(1f),
            )
        }
        Hairline()

        // Clean "+ Add Payment" button row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "LEDGER",
                color = MujiMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.9.sp,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(PowerLogCharcoal)
                    .clickable { showAddPaymentDialog = true }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "+ Add Payment",
                    color = PowerLogWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Hairline()

        // Mixed chronological timeline (newest at top)
        if (khata.timeline.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 36.dp),
            ) {
                Text(
                    text = "No entries yet",
                    color = PowerLogCharcoal,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Assign Motor ON sessions or tap + Add Payment to record cash/UPI.",
                    color = MujiMuted,
                    fontSize = 12.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                itemsIndexed(
                    items = khata.timeline,
                    key = { _, e -> e.id },
                ) { idx, entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = entry.isPayment) {
                                entry.paymentRecord?.let { editingPayment = it }
                            }
                            .padding(horizontal = 24.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusDot(
                            color = if (entry.isPayment) PowerLogGreen else MujiDivider,
                            size = 6.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.description,
                                color = PowerLogCharcoal,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Normal,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                            if (entry.isPayment) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Tap to edit or delete",
                                    color = MujiMuted,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = entry.amountLabel,
                            color = if (entry.isPayment) PowerLogGreen else PowerLogCharcoal,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                    Hairline(startPadding = if (idx < khata.timeline.lastIndex) 24.dp else 0.dp)
                }
            }
        }
    }

    if (showAddPaymentDialog) {
        PaymentFormDialog(
            title = "Add Payment · ${khata.person.name}",
            existing = null,
            onDismiss = { showAddPaymentDialog = false },
            onSave = { amt, dateMs, method, note ->
                onAddPayment(amt, dateMs, method, note)
                showAddPaymentDialog = false
            },
            onRequestDelete = null,
        )
    }

    editingPayment?.let { pay ->
        PaymentFormDialog(
            title = "Edit Payment",
            existing = pay,
            onDismiss = { editingPayment = null },
            onSave = { amt, dateMs, method, note ->
                onUpdatePayment(pay.id, amt, dateMs, method, note)
                editingPayment = null
            },
            onRequestDelete = {
                editingPayment = null
                confirmDeletePayment = pay
            },
        )
    }

    confirmDeletePayment?.let { pay ->
        AlertDialog(
            onDismissRequest = { confirmDeletePayment = null },
            containerColor = PowerLogWhite,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Delete payment?",
                    color = PowerLogCharcoal,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = "Remove ${HisabCalculator.formatInr(pay.amount)} (${pay.method}) from ${khata.person.name}'s khata?",
                    color = MujiMuted,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePayment(pay.id)
                        confirmDeletePayment = null
                    },
                ) {
                    Text("Delete", color = PowerLogRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePayment = null }) {
                    Text("Cancel", color = MujiMuted)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentFormDialog(
    title: String,
    existing: PaymentRecord?,
    onDismiss: () -> Unit,
    onSave: (amount: Double, paidAtMs: Long, method: String, note: String) -> Unit,
    onRequestDelete: (() -> Unit)?,
) {
    var amountText by remember {
        mutableStateOf(
            existing?.amount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty(),
        )
    }
    var dateMs by remember { mutableStateOf(existing?.paidAtMs ?: System.currentTimeMillis()) }
    var method by remember { mutableStateOf(existing?.method ?: "Cash") }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PowerLogWhite,
        tonalElevation = 0.dp,
        title = {
            Text(title, color = PowerLogCharcoal, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    singleLine = true,
                    label = { Text("Amount (₹)", fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PowerLogCharcoal,
                        unfocusedBorderColor = MujiDivider,
                        cursorColor = PowerLogCharcoal,
                        focusedTextColor = PowerLogCharcoal,
                        unfocusedTextColor = PowerLogCharcoal,
                    ),
                    textStyle = TextStyle(fontSize = 15.sp, fontFeatureSettings = "tnum"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .border(BorderStroke(1.dp, MujiDivider), RoundedCornerShape(8.dp))
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Date", color = MujiMuted, fontSize = 13.sp)
                    Text(
                        text = dateFmt.format(Date(dateMs)),
                        color = PowerLogCharcoal,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Cash", "UPI", "Other").forEach { m ->
                        val active = method == m
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) PowerLogCharcoal else PowerLogWhite)
                                .border(
                                    BorderStroke(1.dp, if (active) PowerLogCharcoal else MujiDivider),
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { method = m }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = m,
                                color = if (active) PowerLogWhite else PowerLogCharcoal,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    singleLine = true,
                    label = { Text("Note (optional)", fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PowerLogCharcoal,
                        unfocusedBorderColor = MujiDivider,
                        cursorColor = PowerLogCharcoal,
                        focusedTextColor = PowerLogCharcoal,
                        unfocusedTextColor = PowerLogCharcoal,
                    ),
                    textStyle = TextStyle(fontSize = 14.sp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amt = amountText.trim().toDoubleOrNull()
                    if (amt != null && amt > 0.0) {
                        onSave(amt, dateMs, method, note.trim())
                    }
                },
            ) {
                Text("Save", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row {
                if (onRequestDelete != null) {
                    TextButton(onClick = onRequestDelete) {
                        Text("Delete", color = PowerLogRed, fontWeight = FontWeight.Medium)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = MujiMuted)
                }
            }
        },
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { utc ->
                            // Preserve noon local time so payment sits cleanly on chosen day
                            dateMs = SmsParser.utcPickerMillisToLocalDayStart(utc) + (12 * 3_600_000L)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Select", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = MujiMuted)
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun KhataSummaryCol(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = MujiMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.8.sp,
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun EmptyHisabMessage(rangeLabel: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 36.dp),
    ) {
        Text(
            text = "No entries in $rangeLabel",
            color = PowerLogCharcoal,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Water billing rows appear automatically whenever Motor : ON SMS arrive.",
            color = MujiMuted,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun HisabSessionRow(
    item: HisabSessionItem,
    onChipClick: () -> Unit,
) {
    val isSelf = item.person?.isSelf == true
    val assigned = item.person != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(color = PowerLogGreen, size = 6.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${item.startTime} – ${item.endTime}",
                color = PowerLogCharcoal,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${item.durationLabel}  ·  @ ${HisabCalculator.formatRateLabel(item.ratePerHour)}  ·  ${
                    if (isSelf) "₹0" else HisabCalculator.formatInr(item.amount)
                }",
                color = MujiMuted,
                fontSize = 12.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    when {
                        isSelf -> Color(0xFFF3F4F6)
                        assigned -> PowerLogCharcoal
                        else -> PowerLogWhite
                    },
                )
                .border(
                    BorderStroke(1.dp, if (assigned && !isSelf) PowerLogCharcoal else MujiDivider),
                    RoundedCornerShape(999.dp),
                )
                .clickable(onClick = onChipClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = item.person?.name ?: "+ Name",
                color = when {
                    isSelf -> PowerLogCharcoal
                    assigned -> PowerLogWhite
                    else -> PowerLogCharcoal
                },
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HisabPersonRow(
    summary: HisabPersonSummary,
    onClick: () -> Unit,
) {
    val balColor = when {
        summary.person == null -> MujiMuted
        summary.balanceResult.status == BalanceStatus.DUE -> DueAmber
        else -> PowerLogGreen
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(
            color = when {
                summary.person == null -> MujiDivider
                summary.isSelf -> MujiMuted
                summary.balanceResult.status == BalanceStatus.DUE -> DueAmber
                else -> PowerLogGreen
            },
            size = 6.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = summary.displayName,
                    color = if (summary.person == null) MujiMuted else PowerLogCharcoal,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                if (summary.isSelf) {
                    Text(text = "₹0/hr", color = MujiMuted, fontSize = 11.sp)
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (summary.person == null) {
                    "${HisabCalculator.formatDurationMinutes(summary.totalMinutes)}  ·  ${summary.sessionCount} sessions"
                } else {
                    "Bill ${HisabCalculator.formatInr(summary.totalAmount)}  ·  Paid ${HisabCalculator.formatInr(summary.totalPaid)}"
                },
                color = MujiMuted,
                fontSize = 12.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (summary.person == null) {
                    HisabCalculator.formatInr(summary.totalAmount)
                } else {
                    summary.balanceResult.label
                },
                color = balColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            Text(
                text = if (summary.person != null) "Khata ›" else "Keep ›",
                color = MujiMuted,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun Hairline(startPadding: androidx.compose.ui.unit.Dp = 0.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding)
            .height(1.dp)
            .background(MujiDivider),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NamePickerDialog(
    session: HisabSessionItem,
    people: List<Person>,
    onDismiss: () -> Unit,
    onSelectPerson: (Long) -> Unit,
    onAddAndAssign: (String) -> Unit,
    onClear: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PowerLogWhite,
        tonalElevation = 0.dp,
        title = {
            Column {
                Text("Assign water session", color = PowerLogCharcoal, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${session.startTime} – ${session.endTime}  ·  ${session.durationLabel}  ·  @ ${HisabCalculator.formatRateLabel(session.ratePerHour)}",
                    color = MujiMuted,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    people.forEach { person ->
                        val active = session.person?.id == person.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) PowerLogCharcoal else PowerLogWhite)
                                .border(
                                    BorderStroke(1.dp, if (active) PowerLogCharcoal else MujiDivider),
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { onSelectPerson(person.id) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = if (person.isSelf) "${person.name} (₹0)" else person.name,
                                color = if (active) PowerLogWhite else PowerLogCharcoal,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                Hairline()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("+ Add new name", color = MujiMuted, fontSize = 14.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PowerLogCharcoal,
                            unfocusedBorderColor = MujiDivider,
                            cursorColor = PowerLogCharcoal,
                            focusedTextColor = PowerLogCharcoal,
                            unfocusedTextColor = PowerLogCharcoal,
                        ),
                        textStyle = TextStyle(fontSize = 14.sp),
                    )
                    TextButton(
                        enabled = newName.isNotBlank(),
                        onClick = { onAddAndAssign(newName.trim()) },
                    ) {
                        Text(
                            text = "Save",
                            color = if (newName.isNotBlank()) PowerLogCharcoal else MujiMuted,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PowerLogCharcoal, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = {
            if (session.person != null) {
                TextButton(onClick = onClear) {
                    Text("Clear name", color = PowerLogMuted)
                }
            }
        },
    )
}

@Preview(name = "Hisab Ledger", showSystemUi = true, device = "spec:width=412dp,height=915dp,dpi=420")
@Composable
private fun HisabScreenPreview() {
    PowerLogTheme {
        HisabScreen(
            snapshots = emptyMap(),
            personKhatas = emptyMap(),
            people = listOf(Person(1, "Ramesh"), Person(2, "Suresh"), Person(3, "Apna Khet", true)),
            currentRatePerHour = 30.0,
            onAssignSession = { _, _ -> },
            onAddPersonAndAssign = { _, _ -> },
            onAddPayment = { _, _, _, _, _ -> },
            onUpdatePayment = { _, _, _, _, _ -> },
            onDeletePayment = {},
            onShareKhataToKeep = {},
            onSharePersonToKeep = { _, _ -> },
            onExportHisabCsv = {},
            onOpenRateDialog = {},
        )
    }
}
