package com.example.myapplication.powerlog

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.PowerManager
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class PowerLogUiState(
    val home: HomeUiState = PowerLogSampleData.home,
    val summaries: Map<LogRange, LogRangeSummary> = LogRange.entries.associateWith {
        PowerLogSampleData.summaryFor(it)
    },
    val dailyPoints: List<DailyRuntimePoint> = PowerLogSampleData.sampleDailyPoints,
    val hisabSnapshots: Map<LogRange, HisabSnapshot> = emptyMap(),
    val personKhatas: Map<Long, PersonKhataState> = emptyMap(),
    val people: List<Person> = emptyList(),
    val rateHistory: List<RateEntry> = emptyList(),
    val currentRatePerHour: Double = 30.0,
    val settings: SettingsUiState = SettingsUiState(),
    val isUsingSampleData: Boolean = true,
)

class PowerLogViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val db = PowerLogDb.getInstance(appContext)
    private var currentEvents: List<ParsedSmsEvent> = emptyList()
    private var cachedPeople: List<Person> = emptyList()
    private var cachedRates: List<RateEntry> = emptyList()
    private var cachedAssignments: Map<String, Long?> = emptyMap()
    private var cachedPayments: List<PaymentRecord> = emptyList()
    private var isBackupInProgress: Boolean = false

    private val _uiState = MutableStateFlow(PowerLogUiState())
    val uiState: StateFlow<PowerLogUiState> = _uiState.asStateFlow()

    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val notices = _notices.asSharedFlow()

    private val _requestSmsPermission = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val requestSmsPermission = _requestSmsPermission.asSharedFlow()

    init {
        loadDbAndPrefsAndScan()
        if (PowerLogPrefs.isAutoBackupEnabled(appContext)) {
            PowerLogBackupManager.scheduleNextMidnightBackup(appContext)
            ensureTodayLocalBackup()
        }
        viewModelScope.launch {
            SmsRepository.smsUpdated.collect {
                reloadCachedEvents()
            }
        }
        // Live foreground ticker (no background polling / no foreground service)
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                if (!_uiState.value.isUsingSampleData && currentEvents.isNotEmpty()) {
                    publishState()
                }
            }
        }
    }

    private fun refreshDbCache() {
        cachedPeople = db.getAllPeople()
        cachedRates = db.getRateHistoryDesc()
        cachedAssignments = db.getAllAssignments()
        cachedPayments = db.getAllPayments()
    }

    private fun loadDbAndPrefsAndScan() {
        refreshDbCache()
        val number = PowerLogPrefs.getSmsNumber(appContext)
        val hasPermission = SmsRepository.hasSmsPermissions(appContext)
        val minDate = PowerLogPrefs.getStartDateMillis(appContext)

        if (number.isNotBlank()) {
            currentEvents = PowerLogPrefs.loadCachedEvents(appContext, number)
                .filter { it.timestampMillis >= minDate }
            PowerLogPrefs.saveCachedEvents(appContext, number, currentEvents)
        }
        publishState()

        if (number.isNotBlank() && hasPermission) {
            scanInboxInternal(number, silentIfEmpty = true)
        }
    }

    private fun reloadCachedEvents() {
        val number = PowerLogPrefs.getSmsNumber(appContext)
        if (number.isBlank()) {
            currentEvents = emptyList()
            publishState()
            return
        }
        val minDate = PowerLogPrefs.getStartDateMillis(appContext)
        currentEvents = PowerLogPrefs.loadCachedEvents(appContext, number)
            .filter { it.timestampMillis >= minDate }
        publishState()
    }

    fun onPermissionResult(granted: Boolean) {
        publishState()
        val number = PowerLogPrefs.getSmsNumber(appContext)
        if (granted && number.isNotBlank()) {
            scanInboxInternal(number, silentIfEmpty = false)
        } else if (!granted) {
            _notices.tryEmit("SMS permission denied")
        }
    }

    fun refreshOnResume() {
        refreshDbCache()
        publishState()
        val number = PowerLogPrefs.getSmsNumber(appContext)
        if (number.isNotBlank() && SmsRepository.hasReadSmsPermission(appContext)) {
            scanInboxInternal(number, silentIfEmpty = true)
        }
    }

    fun updateSmsNumber(newNumber: String) {
        val cleaned = newNumber.trim()
        PowerLogPrefs.setSmsNumber(appContext, cleaned)
        PowerLogPrefs.clearCachedEvents(appContext)
        currentEvents = emptyList()

        if (cleaned.isBlank()) {
            PowerLogPrefs.setLastScanTime(appContext, "Never")
            publishState()
            _notices.tryEmit("SMS number cleared · showing sample data")
            return
        }

        publishState()

        if (SmsRepository.hasReadSmsPermission(appContext)) {
            scanInboxInternal(cleaned, silentIfEmpty = false)
        } else {
            _notices.tryEmit("Saved $cleaned · grant SMS permission to scan")
            _requestSmsPermission.tryEmit(Unit)
        }
    }

    fun updateStartDate(selectedMillis: Long) {
        val startOfDay = SmsParser.utcPickerMillisToLocalDayStart(selectedMillis)
        PowerLogPrefs.setStartDateMillis(appContext, startOfDay)
        val label = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(startOfDay))
        val number = PowerLogPrefs.getSmsNumber(appContext)
        if (number.isNotBlank() && SmsRepository.hasReadSmsPermission(appContext)) {
            PowerLogPrefs.clearCachedEvents(appContext)
            currentEvents = emptyList()
            publishState()
            scanInboxInternal(number, silentIfEmpty = false)
        } else {
            publishState()
        }
        _notices.tryEmit("Showing SMS from $label")
    }

    fun updateParseFields(fields: List<String>) {
        PowerLogPrefs.setParseFields(appContext, fields)
        publishState()
        _notices.tryEmit("Parse fields updated")
    }

    fun toggleSplitAtMidnight(enabled: Boolean) {
        PowerLogPrefs.setSplitAtMidnight(appContext, enabled)
        publishState()
    }

    fun scanPastSms() {
        val number = PowerLogPrefs.getSmsNumber(appContext)
        if (number.isBlank()) {
            _notices.tryEmit("Set an SMS Number first in Settings")
            return
        }
        if (!SmsRepository.hasReadSmsPermission(appContext)) {
            _requestSmsPermission.tryEmit(Unit)
            return
        }
        scanInboxInternal(number, silentIfEmpty = false)
    }

    // --- Hisab SQLite Actions ---

    fun assignSession(sessionKey: String, personId: Long?) {
        db.assignSession(sessionKey, personId)
        refreshDbCache()
        publishState()
    }

    fun addPersonAndAssign(sessionKey: String, name: String) {
        val person = db.addPerson(name) ?: return
        db.assignSession(sessionKey, person.id)
        refreshDbCache()
        publishState()
        _notices.tryEmit("Assigned to ${person.name}")
    }

    fun addPerson(name: String) {
        val person = db.addPerson(name) ?: return
        refreshDbCache()
        publishState()
        _notices.tryEmit("Added ${person.name}")
    }

    fun deletePerson(personId: Long) {
        if (db.deletePerson(personId)) {
            refreshDbCache()
            publishState()
            _notices.tryEmit("Name removed · past sessions unassigned")
        }
    }

    fun addRate(ratePerHour: Double, effectiveFromMs: Long) {
        if (ratePerHour <= 0.0) return
        db.addRate(effectiveFromMs, ratePerHour)
        refreshDbCache()
        publishState()
        val label = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(effectiveFromMs))
        _notices.tryEmit("Rate ${HisabCalculator.formatRateLabel(ratePerHour)} from $label")
    }

    // --- Payments Ledger (Khatabook) ---

    fun addPayment(personId: Long, amount: Double, paidAtMs: Long, method: String, note: String) {
        if (amount <= 0.0) return
        db.addPayment(personId, amount, paidAtMs, method, note)
        refreshDbCache()
        publishState()
        _notices.tryEmit("Payment ${HisabCalculator.formatInr(amount)} saved")
    }

    fun updatePayment(id: Long, amount: Double, paidAtMs: Long, method: String, note: String) {
        if (amount <= 0.0) return
        if (db.updatePayment(id, amount, paidAtMs, method, note)) {
            refreshDbCache()
            publishState()
            _notices.tryEmit("Payment updated")
        }
    }

    fun deletePayment(id: Long) {
        if (db.deletePayment(id)) {
            refreshDbCache()
            publishState()
            _notices.tryEmit("Payment deleted")
        }
    }

    fun exportPaymentsCsv() {
        PowerLogShareHelper.sharePaymentsCsv(appContext, cachedPayments, cachedPeople)
    }

    // --- Google Drive Midnight Auto-Backup & Restore ---

    fun updateDriveBackupConfig(url: String, secret: String) {
        val cleanUrl = url.trim()
        PowerLogPrefs.setDriveBackupUrl(appContext, cleanUrl)
        PowerLogPrefs.setDriveBackupSecret(appContext, secret.trim())
        if (cleanUrl.isNotBlank() && PowerLogBackupManager.isValidAppsScriptUrl(cleanUrl)) {
            if (PowerLogPrefs.isAutoBackupEnabled(appContext)) {
                PowerLogBackupManager.scheduleNextMidnightBackup(appContext)
            }
            _notices.tryEmit("Drive backup URL saved")
        } else if (cleanUrl.isBlank()) {
            PowerLogPrefs.setAutoBackupEnabled(appContext, false)
            PowerLogBackupManager.cancelMidnightBackup(appContext)
            _notices.tryEmit("Drive backup URL cleared")
        } else {
            _notices.tryEmit("URL must start with https://script.google.com/")
        }
        publishState()
    }

    fun toggleAutoBackup(enabled: Boolean) {
        PowerLogPrefs.setAutoBackupEnabled(appContext, enabled)
        if (enabled) {
            PowerLogBackupManager.scheduleNextMidnightBackup(appContext)
            ensureTodayLocalBackup(force = true)
            val hasUrl = PowerLogBackupManager.isValidAppsScriptUrl(
                PowerLogPrefs.getDriveBackupUrl(appContext),
            )
            _notices.tryEmit(
                if (hasUrl) {
                    "Midnight auto-backup ON (Local + Google Drive)"
                } else {
                    "Midnight auto-backup ON (Local + Android Drive backup)"
                },
            )
        } else {
            PowerLogBackupManager.cancelMidnightBackup(appContext)
            _notices.tryEmit("Midnight auto-backup turned off")
        }
        publishState()
    }

    private fun ensureTodayLocalBackup(force: Boolean = false) {
        val todayFile = PowerLogBackupManager.buildBackupFileName()
        val lastFile = PowerLogPrefs.getLastLocalBackupFileName(appContext)
        if (!force && lastFile == todayFile) return
        viewModelScope.launch(Dispatchers.IO) {
            PowerLogBackupManager.saveLocalAutoBackup(appContext)
            withContext(Dispatchers.Main) { publishState() }
        }
    }

    fun backupNowToDrive() {
        if (isBackupInProgress) return
        val url = PowerLogPrefs.getDriveBackupUrl(appContext)
        if (!PowerLogBackupManager.isValidAppsScriptUrl(url)) {
            _notices.tryEmit("Set your Google Apps Script URL first")
            return
        }
        isBackupInProgress = true
        publishState()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                PowerLogBackupManager.performDriveBackup(appContext)
            }
            isBackupInProgress = false
            publishState()
            when (result) {
                is BackupUploadResult.Success -> _notices.tryEmit(result.message)
                is BackupUploadResult.Failure -> _notices.tryEmit("Backup failed: ${result.error}")
            }
        }
    }

    fun exportLocalBackupJson() {
        val json = PowerLogBackupManager.exportBackupJson(appContext)
        val fileName = PowerLogBackupManager.buildBackupFileName()
        PowerLogShareHelper.shareBackupJson(appContext, json, fileName)
    }

    fun copyAppsScriptTemplate() {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("PowerLog Apps Script", PowerLogBackupManager.APPS_SCRIPT_TEMPLATE))
        _notices.tryEmit("Apps Script copied to clipboard")
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("Could not open selected file")
                }
            }
            val text = json.getOrElse {
                _notices.tryEmit("Restore failed: ${it.message}")
                return@launch
            }
            val restored = withContext(Dispatchers.IO) {
                PowerLogBackupManager.restoreFromJson(appContext, text)
            }
            restored.onSuccess { payload ->
                refreshDbCache()
                val num = payload.smsNumber
                currentEvents = if (num.isNotBlank()) {
                    PowerLogPrefs.loadCachedEvents(appContext, num)
                } else {
                    emptyList()
                }
                publishState()
                _notices.tryEmit("Restored ${payload.people.size} names & ${payload.payments.size} payments")
            }.onFailure { err ->
                _notices.tryEmit("Invalid backup: ${err.message}")
            }
        }
    }

    fun shareKhataToKeep(khata: PersonKhataState) {
        PowerLogShareHelper.shareKhataToKeep(appContext, khata)
    }

    // --- Export & Share ---

    fun exportCsv(range: LogRange, summaryOverride: LogRangeSummary? = null) {
        val summary = summaryOverride ?: _uiState.value.summaries[range] ?: PowerLogSampleData.summaryFor(range)
        PowerLogShareHelper.shareCsv(
            context = appContext,
            range = range,
            summary = summary,
            people = cachedPeople,
            assignments = cachedAssignments,
            rateHistoryDesc = cachedRates,
        )
    }

    fun exportHisabCsv(range: LogRange) {
        val snapshot = _uiState.value.hisabSnapshots[range] ?: HisabSnapshot()
        PowerLogShareHelper.shareHisabCsv(appContext, range, snapshot)
    }

    fun sharePersonToKeep(summary: HisabPersonSummary, range: LogRange) {
        PowerLogShareHelper.sharePersonKeepNote(appContext, summary, range)
    }

    fun sendToGoogleKeep(range: LogRange, summaryOverride: LogRangeSummary? = null) {
        val state = _uiState.value
        val summary = summaryOverride ?: state.summaries[range] ?: PowerLogSampleData.summaryFor(range)
        PowerLogShareHelper.shareToGoogleKeep(
            context = appContext,
            range = range,
            summary = summary,
            smsNumber = state.settings.smsNumber,
        )
    }

    private fun scanInboxInternal(targetNumber: String, silentIfEmpty: Boolean) {
        viewModelScope.launch {
            val scanned = withContext(Dispatchers.IO) {
                SmsRepository.scanInboxForNumber(appContext, targetNumber)
            }
            if (SmsParser.normalizePhoneKey(PowerLogPrefs.getSmsNumber(appContext)) !=
                SmsParser.normalizePhoneKey(targetNumber)
            ) {
                return@launch
            }
            val minDate = PowerLogPrefs.getStartDateMillis(appContext)
            val cached = PowerLogPrefs.loadCachedEvents(appContext, targetNumber)
            val merged = mergeEvents(scanned, cached, minDate)

            val nowLabel = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date())
            PowerLogPrefs.setLastScanTime(appContext, nowLabel)
            PowerLogPrefs.saveCachedEvents(appContext, targetNumber, merged)
            currentEvents = merged
            publishState()

            if (!silentIfEmpty || merged.isNotEmpty()) {
                val msg = if (merged.isEmpty()) {
                    "No controller SMS found from $targetNumber"
                } else {
                    "Synced ${merged.size} SMS from $targetNumber"
                }
                _notices.tryEmit(msg)
            }
        }
    }

    private fun mergeEvents(
        scanned: List<ParsedSmsEvent>,
        cached: List<ParsedSmsEvent>,
        minDate: Long,
    ): List<ParsedSmsEvent> {
        val result = scanned.filter { it.timestampMillis >= minDate }.toMutableList()
        cached.filter { it.timestampMillis >= minDate }.forEach { liveEv ->
            val exists = result.any { existing ->
                existing.rawBody == liveEv.rawBody &&
                    kotlin.math.abs(existing.timestampMillis - liveEv.timestampMillis) < 60_000L
            }
            if (!exists) result.add(liveEv)
        }
        return result.sortedBy { it.timestampMillis }
    }

    private fun isBatteryOptimizationIgnored(): Boolean {
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(appContext.packageName)
    }

    private fun buildHisabSnapshots(summaries: Map<LogRange, LogRangeSummary>): Map<LogRange, HisabSnapshot> =
        LogRange.entries.associateWith { range ->
            val summary = summaries[range] ?: return@associateWith HisabSnapshot()
            val headers = summary.groups.associate { it.dayStartMillis to it.dateHeader }
            val motorOnIntervals = summary.groups
                .flatMap { it.sessions }
                .filter { it.state == IntervalState.ON && it.detail.contains("Motor ON", ignoreCase = true) }
            HisabCalculator.buildSnapshot(
                motorOnIntervals = motorOnIntervals,
                people = cachedPeople,
                assignments = cachedAssignments,
                rateHistoryDesc = cachedRates,
                payments = cachedPayments,
                rangeHeaderByDay = headers,
            )
        }

    private fun buildPersonKhatas(summaries: Map<LogRange, LogRangeSummary>): Map<Long, PersonKhataState> {
        val lifeSummary = summaries[LogRange.Life] ?: return emptyMap()
        val allMotorOn = lifeSummary.groups
            .flatMap { it.sessions }
            .filter { it.state == IntervalState.ON && it.detail.contains("Motor ON", ignoreCase = true) }
        return cachedPeople.associate { person ->
            person.id to HisabCalculator.buildPersonKhata(
                person = person,
                allMotorOnIntervals = allMotorOn,
                assignments = cachedAssignments,
                rateHistoryDesc = cachedRates,
                allPayments = cachedPayments,
            )
        }
    }

    private fun publishState() {
        val number = PowerLogPrefs.getSmsNumber(appContext)
        val parseFields = PowerLogPrefs.getParseFields(appContext)
        val splitMidnight = PowerLogPrefs.isSplitAtMidnight(appContext)
        val lastScan = PowerLogPrefs.getLastScanTime(appContext)
        val hasPerm = SmsRepository.hasSmsPermissions(appContext)
        val batteryOk = isBatteryOptimizationIgnored()
        val startDateMs = PowerLogPrefs.getStartDateMillis(appContext)
        val startDateLabel = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(startDateMs))
        val currentRate = HisabCalculator.getRateForTimestamp(System.currentTimeMillis(), cachedRates)
        val driveUrl = PowerLogPrefs.getDriveBackupUrl(appContext)
        val driveSecret = PowerLogPrefs.getDriveBackupSecret(appContext)
        val autoBackup = PowerLogPrefs.isAutoBackupEnabled(appContext)
        val lastBackupMs = PowerLogPrefs.getLastBackupTimeMs(appContext)
        val lastLocalMs = PowerLogPrefs.getLastLocalBackupTimeMs(appContext)
        val effectiveLastMs = maxOf(lastBackupMs, lastLocalMs)
        val lastBackupLabel = if (effectiveLastMs > 0L) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(effectiveLastMs))
        } else {
            "Scheduled 12:00 AM"
        }
        val lastBackupStatus = when {
            PowerLogPrefs.getLastBackupStatus(appContext).isNotBlank() ->
                PowerLogPrefs.getLastBackupStatus(appContext)
            lastLocalMs > 0L -> "Saved in Documents/PowerLog"
            else -> ""
        }

        if (number.isBlank()) {
            val sampleSummaries = LogRange.entries.associateWith { PowerLogSampleData.summaryFor(it) }
            val sessionCount = sampleSummaries[LogRange.Month]?.groups?.sumOf { it.sessions.size } ?: 0
            val hisabSnapshots = buildHisabSnapshots(sampleSummaries)
            val personKhatas = buildPersonKhatas(sampleSummaries)
            _uiState.value = PowerLogUiState(
                home = PowerLogSampleData.home,
                summaries = sampleSummaries,
                dailyPoints = PowerLogSampleData.sampleDailyPoints,
                hisabSnapshots = hisabSnapshots,
                personKhatas = personKhatas,
                people = cachedPeople,
                rateHistory = cachedRates,
                currentRatePerHour = currentRate,
                settings = SettingsUiState(
                    smsNumber = "",
                    parseFields = parseFields,
                    lastScanTime = lastScan,
                    matchedSmsCount = 0,
                    hasSmsPermission = hasPerm,
                    batteryOptimizationIgnored = batteryOk,
                    startDateMillis = startDateMs,
                    startDateLabel = startDateLabel,
                    sessionCount = sessionCount,
                    csvSizeLabel = "Sample",
                    splitAtMidnight = splitMidnight,
                    xiaomiPermissionsOk = hasPerm && batteryOk,
                    currentRatePerHour = currentRate,
                    rateHistory = cachedRates,
                    people = cachedPeople,
                    paymentCount = cachedPayments.size,
                    driveBackupUrl = driveUrl,
                    driveBackupSecret = driveSecret,
                    autoBackupEnabled = autoBackup,
                    lastBackupLabel = lastBackupLabel,
                    lastBackupStatus = lastBackupStatus,
                    isBackupInProgress = isBackupInProgress,
                ),
                isUsingSampleData = true,
            )
            return
        }

        val computed = SmsParser.computePowerLog(
            events = currentEvents,
            configuredNumber = number,
            parseFields = parseFields,
            splitAtMidnight = splitMidnight,
            minDateMillis = startDateMs,
        )
        val hisabSnapshots = buildHisabSnapshots(computed.summaries)
        val personKhatas = buildPersonKhatas(computed.summaries)
        val approxKb = maxOf(1, (computed.eventCount * 160) / 1024)

        _uiState.value = PowerLogUiState(
            home = computed.home,
            summaries = computed.summaries,
            dailyPoints = computed.dailyPoints,
            hisabSnapshots = hisabSnapshots,
            personKhatas = personKhatas,
            people = cachedPeople,
            rateHistory = cachedRates,
            currentRatePerHour = currentRate,
            settings = SettingsUiState(
                smsNumber = number,
                parseFields = parseFields,
                lastScanTime = lastScan,
                matchedSmsCount = computed.eventCount,
                hasSmsPermission = hasPerm,
                batteryOptimizationIgnored = batteryOk,
                startDateMillis = startDateMs,
                startDateLabel = startDateLabel,
                sessionCount = computed.totalSessionCount,
                csvSizeLabel = if (computed.eventCount == 0) "0 KB" else "~$approxKb KB",
                splitAtMidnight = splitMidnight,
                xiaomiPermissionsOk = hasPerm && batteryOk,
                currentRatePerHour = currentRate,
                rateHistory = cachedRates,
                people = cachedPeople,
                paymentCount = cachedPayments.size,
                driveBackupUrl = driveUrl,
                driveBackupSecret = driveSecret,
                autoBackupEnabled = autoBackup,
                lastBackupLabel = lastBackupLabel,
                lastBackupStatus = lastBackupStatus,
                isBackupInProgress = isBackupInProgress,
            ),
            isUsingSampleData = false,
        )
    }
}
