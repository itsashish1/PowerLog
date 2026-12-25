package com.example.myapplication.powerlog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.PowerLogCharcoal
import com.example.myapplication.ui.theme.PowerLogGreen
import com.example.myapplication.ui.theme.PowerLogMuted
import com.example.myapplication.ui.theme.PowerLogOffDot
import com.example.myapplication.ui.theme.PowerLogRed
import com.example.myapplication.ui.theme.PowerLogTheme
import com.example.myapplication.ui.theme.PowerLogWhite
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val SettingsDivider = Color(0xFFECEFF3)
private val SettingsMuted = Color(0xFF8C95A3)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: SettingsUiState,
    openRateDialogInitially: Boolean = false,
    onConsumeOpenRateDialog: () -> Unit = {},
    onUpdateSmsNumber: (String) -> Unit,
    onUpdateParseFields: (List<String>) -> Unit,
    onUpdateStartDate: (Long) -> Unit,
    onAddRate: (ratePerHour: Double, effectiveFromMs: Long) -> Unit = { _, _ -> },
    onAddPerson: (String) -> Unit = {},
    onDeletePerson: (Long) -> Unit = {},
    onScanPastSms: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPaymentsCsv: () -> Unit = {},
    onGoogleKeepShare: () -> Unit,
    onToggleSplitAtMidnight: (Boolean) -> Unit,
    onRequestSmsPermission: () -> Unit = {},
    onUpdateDriveBackupConfig: (url: String, secret: String) -> Unit = { _, _ -> },
    onToggleAutoBackup: (Boolean) -> Unit = {},
    onBackupNowToDrive: () -> Unit = {},
    onCopyAppsScript: () -> Unit = {},
    onExportLocalBackup: () -> Unit = {},
    onRestoreBackupClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showNumberDialog by remember { mutableStateOf(false) }
    var showFieldsDialog by remember { mutableStateOf(false) }
    var showXiaomiDialog by remember { mutableStateOf(false) }
    var showStartDateDialog by remember { mutableStateOf(false) }
    var showRateDialog by remember { mutableStateOf(false) }
    var showRateHistoryDialog by remember { mutableStateOf(false) }
    var showSavedNamesDialog by remember { mutableStateOf(false) }
    var showDriveSetupDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openRateDialogInitially) {
        if (openRateDialogInitially) {
            showRateDialog = true
            onConsumeOpenRateDialog()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PowerLogWhite)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Minimal Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Settings",
                    color = PowerLogCharcoal,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                )
                Text(
                    text = "SMS source, billing & device checks",
                    color = SettingsMuted,
                    fontSize = 12.sp,
                )
            }
            GlassPill {
                val backupActive = settings.autoBackupEnabled
                StatusDot(color = if (backupActive) PowerLogGreen else SettingsMuted, size = 6.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (backupActive) "AUTO BACKUP" else "LOCAL",
                    color = PowerLogCharcoal,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                )
            }
        }

        // WATER BILLING SECTION (Hisab)
        SectionHeader(title = "WATER BILLING")
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp) {
            Column {
                SettingsRow(
                    icon = PowerLogIcons.Hisab,
                    title = "Current rate",
                    subtitle = "${HisabCalculator.formatInr(settings.currentRatePerHour)} / hr  ·  Change",
                    onClick = { showRateDialog = true },
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Clock,
                    title = "Rate history",
                    subtitle = "${settings.rateHistory.size.coerceAtLeast(1)} saved rate entries",
                    onClick = { showRateHistoryDialog = true },
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Phone,
                    title = "Saved names",
                    subtitle = if (settings.people.isEmpty()) {
                        "Apna Khet"
                    } else {
                        "${settings.people.size} names saved"
                    },
                    onClick = { showSavedNamesDialog = true },
                    trailing = { Chevron() },
                )
            }
        }

        SectionHeader(title = "SMS SOURCE")
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp) {
            Column {
                SettingsRow(
                    icon = PowerLogIcons.Phone,
                    title = "SMS Number",
                    subtitle = settings.smsNumberDisplay,
                    onClick = { showNumberDialog = true },
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Settings,
                    title = "Parse fields",
                    subtitle = settings.parseFieldsSummary,
                    onClick = { showFieldsDialog = true },
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Calendar,
                    title = "Data from date",
                    subtitle = "Showing SMS from ${settings.startDateLabel}",
                    onClick = { showStartDateDialog = true },
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                val scanSubtitle = when {
                    !settings.hasSmsPermission -> "Tap to grant SMS permission"
                    settings.smsNumber.isBlank() -> "Set an SMS Number first"
                    else -> "${settings.matchedSmsCount} matched · Last ${settings.lastScanTime}"
                }
                SettingsRow(
                    icon = PowerLogIcons.Refresh,
                    title = "Scan past SMS",
                    subtitle = scanSubtitle,
                    onClick = onScanPastSms,
                    trailing = { Chevron() },
                )
            }
        }

        SectionHeader(title = "EXPORT")
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp) {
            Column {
                SettingsRow(
                    icon = PowerLogIcons.Download,
                    title = "Export CSV",
                    subtitle = "${settings.sessionCount} intervals · ${settings.csvSizeLabel}",
                    onClick = onExportCsv,
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Hisab,
                    title = "Export Payments CSV",
                    subtitle = "${settings.paymentCount} payment records",
                    onClick = onExportPaymentsCsv,
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Share,
                    title = "Google Keep share",
                    subtitle = settings.keepFormat,
                    onClick = onGoogleKeepShare,
                    trailing = { Chevron() },
                )
            }
        }

        SectionHeader(title = "BACKUP & GOOGLE DRIVE")
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp) {
            Column {
                SettingsRow(
                    icon = PowerLogIcons.Refresh,
                    title = "Midnight auto-backup",
                    subtitle = when {
                        settings.autoBackupEnabled && settings.driveBackupUrl.isNotBlank() ->
                            "ON · 12:00 AM daily (Local + Drive folder)"
                        settings.autoBackupEnabled ->
                            "ON · 12:00 AM daily (Documents/PowerLog + OS Drive backup)"
                        else -> "Off · tap to enable daily 12:00 AM backup"
                    },
                    onClick = { onToggleAutoBackup(!settings.autoBackupEnabled) },
                    trailing = {
                        Switch(
                            checked = settings.autoBackupEnabled,
                            onCheckedChange = onToggleAutoBackup,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PowerLogWhite,
                                checkedTrackColor = PowerLogCharcoal,
                                checkedBorderColor = PowerLogCharcoal,
                                uncheckedThumbColor = SettingsMuted,
                                uncheckedTrackColor = PowerLogWhite,
                                uncheckedBorderColor = SettingsDivider,
                            ),
                        )
                    },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Share,
                    title = "Google Drive setup (optional)",
                    subtitle = if (settings.driveBackupUrl.isBlank()) {
                        "Auto OS Drive backup active · tap for Drive folder copy"
                    } else {
                        "Connected · tap to edit or copy script"
                    },
                    onClick = { showDriveSetupDialog = true },
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                val nowSubtitle = when {
                    settings.isBackupInProgress -> "Uploading backup to Google Drive..."
                    settings.lastBackupStatus.isNotBlank() -> "${settings.lastBackupLabel} · ${settings.lastBackupStatus}"
                    else -> "Last backup: ${settings.lastBackupLabel}"
                }
                SettingsRow(
                    icon = PowerLogIcons.Download,
                    title = "Backup now to Drive",
                    subtitle = nowSubtitle,
                    onClick = onBackupNowToDrive,
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Download,
                    title = "Export local backup (.json)",
                    subtitle = "Save or share complete backup file",
                    onClick = onExportLocalBackup,
                    trailing = { Chevron() },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = PowerLogIcons.Refresh,
                    title = "Restore from backup (.json)",
                    subtitle = "Pick saved file from Drive or phone",
                    onClick = onRestoreBackupClick,
                    trailing = { Chevron() },
                )
            }
        }

        SectionHeader(title = "LOGGING & DEVICE")
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp) {
            Column {
                SettingsRow(
                    icon = PowerLogIcons.Clock,
                    title = "Split at midnight",
                    subtitle = "Divide overnight sessions at 00:00",
                    onClick = { onToggleSplitAtMidnight(!settings.splitAtMidnight) },
                    trailing = {
                        Switch(
                            checked = settings.splitAtMidnight,
                            onCheckedChange = onToggleSplitAtMidnight,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PowerLogWhite,
                                checkedTrackColor = PowerLogCharcoal,
                                checkedBorderColor = PowerLogCharcoal,
                                uncheckedThumbColor = SettingsMuted,
                                uncheckedTrackColor = PowerLogWhite,
                                uncheckedBorderColor = SettingsDivider,
                            ),
                        )
                    },
                )
                PowerLogHairline(modifier = Modifier.padding(horizontal = 16.dp))
                val allOk = settings.hasSmsPermission && settings.batteryOptimizationIgnored
                SettingsRow(
                    icon = PowerLogIcons.Shield,
                    title = "Xiaomi permission check",
                    subtitle = "SMS · Battery saver · Autostart",
                    onClick = { showXiaomiDialog = true },
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusDot(
                                color = if (allOk) PowerLogGreen else PowerLogOffDot,
                                size = 6.dp,
                            )
                            Text(
                                text = if (allOk) "OK" else "Check",
                                color = SettingsMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Chevron()
                        }
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "PowerLog · Local-first + Drive Backup · v1.0",
            color = SettingsMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }

    // --- Google Drive Apps Script Setup Dialog ---
    if (showDriveSetupDialog) {
        var urlDraft by remember { mutableStateOf(settings.driveBackupUrl) }
        var secretDraft by remember { mutableStateOf(settings.driveBackupSecret) }
        AlertDialog(
            onDismissRequest = { showDriveSetupDialog = false },
            containerColor = PowerLogWhite,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Google Drive backup setup",
                    color = PowerLogCharcoal,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "1. Tap \"Copy Script\" below.\n" +
                            "2. Open script.google.com → New project → paste & Save.\n" +
                            "3. Deploy → New deployment → Web app (Execute as: Me, Access: Anyone).\n" +
                            "4. Paste the Web app URL below.",
                        color = SettingsMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    TextButton(
                        onClick = onCopyAppsScript,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF6F8FA)),
                    ) {
                        Text(
                            text = "Copy Apps Script",
                            color = PowerLogCharcoal,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        singleLine = true,
                        label = { Text("Web app URL (https://script.google.com/...)", fontSize = 11.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PowerLogCharcoal,
                            unfocusedBorderColor = SettingsDivider,
                            cursorColor = PowerLogCharcoal,
                            focusedTextColor = PowerLogCharcoal,
                            unfocusedTextColor = PowerLogCharcoal,
                        ),
                        textStyle = TextStyle(fontSize = 13.sp),
                    )
                    OutlinedTextField(
                        value = secretDraft,
                        onValueChange = { secretDraft = it },
                        singleLine = true,
                        label = { Text("Optional secret (must match SECRET in script)", fontSize = 11.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PowerLogCharcoal,
                            unfocusedBorderColor = SettingsDivider,
                            cursorColor = PowerLogCharcoal,
                            focusedTextColor = PowerLogCharcoal,
                            unfocusedTextColor = PowerLogCharcoal,
                        ),
                        textStyle = TextStyle(fontSize = 13.sp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateDriveBackupConfig(urlDraft, secretDraft)
                        showDriveSetupDialog = false
                    },
                ) {
                    Text("Save", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDriveSetupDialog = false }) {
                    Text("Cancel", color = SettingsMuted)
                }
            },
        )
    }

    // --- Add New Rate (with Effective Date, append-only) ---
    if (showRateDialog) {
        val todayStart = remember {
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        var rateText by remember {
            mutableStateOf(
                if (settings.currentRatePerHour % 1.0 == 0.0) {
                    settings.currentRatePerHour.toInt().toString()
                } else {
                    settings.currentRatePerHour.toString()
                },
            )
        }
        var effectiveMs by remember { mutableStateOf(todayStart) }
        var showEffDatePicker by remember { mutableStateOf(false) }
        val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

        AlertDialog(
            onDismissRequest = { showRateDialog = false },
            containerColor = PowerLogWhite,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Set new rate",
                    color = PowerLogCharcoal,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Applies only from the chosen date forward. Past sessions always keep their original rate.",
                        color = SettingsMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        singleLine = true,
                        label = { Text("New Rate (₹/hr)", fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PowerLogCharcoal,
                            unfocusedBorderColor = SettingsDivider,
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
                            .clickable { showEffDatePicker = true }
                            .background(Color(0xFFF6F8FA))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Effective from", color = SettingsMuted, fontSize = 13.sp)
                        Text(
                            text = "${dateFmt.format(Date(effectiveMs))} · 00:00",
                            color = PowerLogCharcoal,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = rateText.trim().toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) {
                            onAddRate(parsed, effectiveMs)
                            showRateDialog = false
                        }
                    },
                ) {
                    Text("Save rate", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRateDialog = false }) {
                    Text("Cancel", color = SettingsMuted)
                }
            },
        )

        if (showEffDatePicker) {
            val dpState = rememberDatePickerState(initialSelectedDateMillis = effectiveMs)
            DatePickerDialog(
                onDismissRequest = { showEffDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            dpState.selectedDateMillis?.let { utc ->
                                effectiveMs = SmsParser.utcPickerMillisToLocalDayStart(utc)
                            }
                            showEffDatePicker = false
                        },
                    ) {
                        Text("Select", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEffDatePicker = false }) {
                        Text("Cancel", color = SettingsMuted)
                    }
                },
            ) {
                DatePicker(state = dpState)
            }
        }
    }

    // --- Read-only Rate History Dialog ---
    if (showRateHistoryDialog) {
        val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
        AlertDialog(
            onDismissRequest = { showRateHistoryDialog = false },
            containerColor = PowerLogWhite,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Rate history",
                    color = PowerLogCharcoal,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column {
                    val entries = settings.rateHistory.ifEmpty {
                        listOf(RateEntry(0, 0L, 30.0, 0L))
                    }
                    entries.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = HisabCalculator.formatRateLabel(entry.ratePerHour),
                                color = PowerLogCharcoal,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                            Text(
                                text = if (entry.effectiveFromMs == 0L) {
                                    "Default (all past)"
                                } else {
                                    "From ${dateFmt.format(Date(entry.effectiveFromMs))}"
                                },
                                color = SettingsMuted,
                                fontSize = 12.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                        if (idx < entries.lastIndex) PowerLogHairline()
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRateHistoryDialog = false
                        showRateDialog = true
                    },
                ) {
                    Text("+ New rate", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRateHistoryDialog = false }) {
                    Text("Close", color = SettingsMuted)
                }
            },
        )
    }

    // --- Saved Names Dialog (view / add / delete) ---
    if (showSavedNamesDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavedNamesDialog = false },
            containerColor = PowerLogWhite,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Saved names",
                    color = PowerLogCharcoal,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            placeholder = { Text("Add name", color = SettingsMuted, fontSize = 14.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PowerLogCharcoal,
                                unfocusedBorderColor = SettingsDivider,
                                cursorColor = PowerLogCharcoal,
                                focusedTextColor = PowerLogCharcoal,
                                unfocusedTextColor = PowerLogCharcoal,
                            ),
                            textStyle = TextStyle(fontSize = 14.sp),
                        )
                        TextButton(
                            enabled = newName.isNotBlank(),
                            onClick = {
                                onAddPerson(newName.trim())
                                newName = ""
                            },
                        ) {
                            Text(
                                "Add",
                                color = if (newName.isNotBlank()) PowerLogCharcoal else SettingsMuted,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    PowerLogHairline()
                    settings.people.forEachIndexed { idx, person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = person.name,
                                    color = PowerLogCharcoal,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (person.isSelf) {
                                    Text(
                                        text = "Self · ₹0/hr",
                                        color = SettingsMuted,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            if (!person.isSelf) {
                                Icon(
                                    imageVector = PowerLogIcons.Trash,
                                    contentDescription = "Delete ${person.name}",
                                    tint = PowerLogRed,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { onDeletePerson(person.id) },
                                )
                            }
                        }
                        if (idx < settings.people.lastIndex) PowerLogHairline()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSavedNamesDialog = false }) {
                    Text("Done", color = PowerLogCharcoal, fontWeight = FontWeight.Medium)
                }
            },
        )
    }

    if (showNumberDialog) {
        var draft by remember { mutableStateOf(settings.smsNumber) }
        AlertDialog(
            onDismissRequest = { showNumberDialog = false },
            containerColor = PowerLogWhite,
            tonalElevation = 0.dp,
            title = {
                Text("SMS Number", color = PowerLogCharcoal, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column {
                    Text(
                        text = "PowerLog only reads controller SMS from this number. Changing it switches immediately.",
                        color = SettingsMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        placeholder = { Text(text = "+91 70071 23708", color = SettingsMuted, fontSize = 15.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PowerLogCharcoal,
                            unfocusedBorderColor = SettingsDivider,
                            cursorColor = PowerLogCharcoal,
                            focusedTextColor = PowerLogCharcoal,
                            unfocusedTextColor = PowerLogCharcoal,
                        ),
                        textStyle = TextStyle(fontSize = 15.sp, fontFeatureSettings = "tnum"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateSmsNumber(draft.trim())
                        showNumberDialog = false
                    },
                ) {
                    Text("Save", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row {
                    if (settings.smsNumber.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onUpdateSmsNumber("")
                                showNumberDialog = false
                            },
                        ) {
                            Text("Clear", color = SettingsMuted)
                        }
                    }
                    TextButton(onClick = { showNumberDialog = false }) {
                        Text("Cancel", color = SettingsMuted)
                    }
                }
            },
        )
    }

    if (showFieldsDialog) {
        val selected = remember { mutableStateListOf<String>().apply { addAll(settings.parseFields) } }
        AlertDialog(
            onDismissRequest = { showFieldsDialog = false },
            containerColor = PowerLogWhite,
            tonalElevation = 0.dp,
            title = {
                Text("Parse fields", color = PowerLogCharcoal, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column {
                    PowerLogSampleData.allParseFields.forEach { field ->
                        val isChecked = field in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (isChecked) selected.remove(field) else selected.add(field) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (field !in selected) selected.add(field)
                                    } else {
                                        selected.remove(field)
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = PowerLogCharcoal,
                                    uncheckedColor = SettingsMuted,
                                    checkmarkColor = PowerLogWhite,
                                ),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = field, color = PowerLogCharcoal, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateParseFields(PowerLogSampleData.allParseFields.filter { it in selected })
                        showFieldsDialog = false
                    },
                ) {
                    Text("Done", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFieldsDialog = false }) {
                    Text("Cancel", color = SettingsMuted)
                }
            },
        )
    }

    if (showStartDateDialog) {
        val state = rememberDatePickerState(initialSelectedDateMillis = settings.startDateMillis)
        DatePickerDialog(
            onDismissRequest = { showStartDateDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let(onUpdateStartDate)
                        showStartDateDialog = false
                    },
                ) {
                    Text("Apply", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDateDialog = false }) {
                    Text("Cancel", color = SettingsMuted)
                }
            },
        ) {
            DatePicker(state = state)
        }
    }

    if (showXiaomiDialog) {
        AlertDialog(
            onDismissRequest = { showXiaomiDialog = false },
            containerColor = PowerLogWhite,
            tonalElevation = 0.dp,
            title = {
                Text("Xiaomi permission check", color = PowerLogCharcoal, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column {
                    PermissionCheckLine(
                        label = "Receive & read SMS",
                        status = if (settings.hasSmsPermission) "Granted" else "Not granted",
                        ok = settings.hasSmsPermission,
                    )
                    PowerLogHairline(modifier = Modifier.padding(vertical = 10.dp))
                    PermissionCheckLine(
                        label = "Battery saver",
                        status = if (settings.batteryOptimizationIgnored) "Unrestricted" else "Restricted",
                        ok = settings.batteryOptimizationIgnored,
                    )
                    PowerLogHairline(modifier = Modifier.padding(vertical = 10.dp))
                    PermissionCheckLine(label = "Autostart enabled", status = "Check in Settings", ok = true)
                    PowerLogHairline(modifier = Modifier.padding(vertical = 10.dp))
                    PermissionCheckLine(label = "Lock app in recents", status = "Recommended", ok = true)
                }
            },
            confirmButton = {
                if (!settings.hasSmsPermission) {
                    TextButton(
                        onClick = {
                            showXiaomiDialog = false
                            onRequestSmsPermission()
                        },
                    ) {
                        Text("Grant SMS", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(onClick = { showXiaomiDialog = false }) {
                        Text("Close", color = PowerLogCharcoal, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                if (!settings.hasSmsPermission) {
                    TextButton(onClick = { showXiaomiDialog = false }) {
                        Text("Close", color = SettingsMuted)
                    }
                }
            },
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF6F8FA)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PowerLogCharcoal,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = PowerLogCharcoal,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = SettingsMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        trailing()
    }
}

@Composable
private fun Chevron() {
    Icon(
        imageVector = PowerLogIcons.ChevronRight,
        contentDescription = null,
        tint = SettingsMuted,
        modifier = Modifier.size(16.dp),
    )
}

@Composable
private fun PermissionCheckLine(label: String, status: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusDot(color = if (ok) PowerLogGreen else PowerLogOffDot, size = 6.dp)
            Text(text = label, color = PowerLogCharcoal, fontSize = 14.sp)
        }
        Text(text = status, color = SettingsMuted, fontSize = 12.sp)
    }
}

@Preview(name = "Settings Screen", showSystemUi = true, device = "spec:width=412dp,height=915dp,dpi=420")
@Composable
private fun SettingsScreenPreview() {
    PowerLogTheme {
        SettingsScreen(
            settings = SettingsUiState(),
            onUpdateSmsNumber = {},
            onUpdateParseFields = {},
            onUpdateStartDate = {},
            onScanPastSms = {},
            onExportCsv = {},
            onGoogleKeepShare = {},
            onToggleSplitAtMidnight = {},
        )
    }
}
