package com.example.myapplication.powerlog

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.ui.theme.PowerLogCharcoal
import com.example.myapplication.ui.theme.PowerLogTheme
import com.example.myapplication.ui.theme.PowerLogWhite

private val NavDivider = Color(0xFFECEFF3)
private val NavMuted = Color(0xFF8C95A3)
private val NavActivePill = Color(0xFFF3F5F8)

@Composable
fun PowerLogApp(
    viewModel: PowerLogViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var currentTab by rememberSaveable { mutableStateOf(PowerLogTab.Home) }
    var pendingLogDateFilter by remember { mutableStateOf(DateFilter()) }
    var openRateDialogOnSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.READ_SMS] == true ||
            result[Manifest.permission.RECEIVE_SMS] == true
        viewModel.onPermissionResult(granted)
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.restoreBackupFromUri(uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short,
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.requestSmsPermission.collect {
            smsPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_SMS,
                    Manifest.permission.RECEIVE_SMS,
                ),
            )
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(PowerLogWhite)
            .statusBarsPadding(),
        containerColor = PowerLogWhite,
        contentColor = PowerLogCharcoal,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(6.dp),
                    containerColor = PowerLogCharcoal,
                    contentColor = PowerLogWhite,
                ) {
                    Text(
                        text = data.visuals.message,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }
        },
        bottomBar = {
            MinimalBottomBar(
                selectedTab = currentTab,
                onSelectTab = { currentTab = it },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PowerLogWhite)
                .padding(innerPadding),
        ) {
            Crossfade(
                targetState = currentTab,
                animationSpec = tween(durationMillis = 150),
                label = "PowerLogTabTransition",
            ) { tab ->
                when (tab) {
                    PowerLogTab.Home -> HomeScreen(
                        uiState = uiState.home,
                        isUsingSampleData = uiState.isUsingSampleData,
                        onViewAllClick = { currentTab = PowerLogTab.Log },
                        onOpenGraphClick = { currentTab = PowerLogTab.Hisab },
                    )
                    PowerLogTab.Graph -> GraphScreen(
                        dailyPoints = uiState.dailyPoints,
                        isUsingSampleData = uiState.isUsingSampleData,
                        onOpenDateInLog = { dayMillis ->
                            pendingLogDateFilter = DateFilter(
                                startMillis = dayMillis,
                                endMillis = dayMillis,
                            )
                            currentTab = PowerLogTab.Log
                        },
                    )
                    PowerLogTab.Log -> LogScreen(
                        summaries = uiState.summaries,
                        initialDateFilter = pendingLogDateFilter,
                        onConsumeInitialDateFilter = { pendingLogDateFilter = DateFilter() },
                        onExportCsv = { range, summary -> viewModel.exportCsv(range, summary) },
                        onSendToKeep = { range, summary -> viewModel.sendToGoogleKeep(range, summary) },
                    )
                    PowerLogTab.Hisab -> HisabScreen(
                        snapshots = uiState.hisabSnapshots,
                        personKhatas = uiState.personKhatas,
                        people = uiState.people,
                        currentRatePerHour = uiState.currentRatePerHour,
                        onAssignSession = { key, personId -> viewModel.assignSession(key, personId) },
                        onAddPersonAndAssign = { key, name -> viewModel.addPersonAndAssign(key, name) },
                        onAddPayment = { pid, amt, dateMs, method, note ->
                            viewModel.addPayment(pid, amt, dateMs, method, note)
                        },
                        onUpdatePayment = { id, amt, dateMs, method, note ->
                            viewModel.updatePayment(id, amt, dateMs, method, note)
                        },
                        onDeletePayment = { id -> viewModel.deletePayment(id) },
                        onShareKhataToKeep = { khata -> viewModel.shareKhataToKeep(khata) },
                        onSharePersonToKeep = { summary, range -> viewModel.sharePersonToKeep(summary, range) },
                        onExportHisabCsv = { range -> viewModel.exportHisabCsv(range) },
                        onOpenRateDialog = {
                            openRateDialogOnSettings = true
                            currentTab = PowerLogTab.Settings
                        },
                    )
                    PowerLogTab.Settings -> SettingsScreen(
                        settings = uiState.settings,
                        openRateDialogInitially = openRateDialogOnSettings,
                        onConsumeOpenRateDialog = { openRateDialogOnSettings = false },
                        onUpdateSmsNumber = { number -> viewModel.updateSmsNumber(number) },
                        onUpdateParseFields = { fields -> viewModel.updateParseFields(fields) },
                        onUpdateStartDate = { millis -> viewModel.updateStartDate(millis) },
                        onAddRate = { rate, effectiveMs -> viewModel.addRate(rate, effectiveMs) },
                        onAddPerson = { name -> viewModel.addPerson(name) },
                        onDeletePerson = { id -> viewModel.deletePerson(id) },
                        onScanPastSms = { viewModel.scanPastSms() },
                        onExportCsv = { viewModel.exportCsv(LogRange.Month) },
                        onExportPaymentsCsv = { viewModel.exportPaymentsCsv() },
                        onGoogleKeepShare = { viewModel.sendToGoogleKeep(LogRange.Day) },
                        onToggleSplitAtMidnight = { enabled ->
                            viewModel.toggleSplitAtMidnight(enabled)
                        },
                        onRequestSmsPermission = {
                            smsPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_SMS,
                                    Manifest.permission.RECEIVE_SMS,
                                ),
                            )
                        },
                        onUpdateDriveBackupConfig = { url, secret ->
                            viewModel.updateDriveBackupConfig(url, secret)
                        },
                        onToggleAutoBackup = { enabled ->
                            viewModel.toggleAutoBackup(enabled)
                        },
                        onBackupNowToDrive = { viewModel.backupNowToDrive() },
                        onCopyAppsScript = { viewModel.copyAppsScriptTemplate() },
                        onExportLocalBackup = { viewModel.exportLocalBackupJson() },
                        onRestoreBackupClick = {
                            restoreBackupLauncher.launch(arrayOf("*/*"))
                        },
                    )
                }
            }
        }
    }
}

/**
 * Clean minimalist 5-tab bottom bar: Home · Graph · Log · Hisab · Settings
 */
@Composable
fun MinimalBottomBar(
    selectedTab: PowerLogTab,
    onSelectTab: (PowerLogTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PowerLogWhite)
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(NavDivider),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            PowerLogTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val tint = if (isSelected) PowerLogCharcoal else NavMuted
                val icon = when (tab) {
                    PowerLogTab.Home -> PowerLogIcons.Home
                    PowerLogTab.Graph -> PowerLogIcons.Graph
                    PowerLogTab.Log -> PowerLogIcons.Log
                    PowerLogTab.Hisab -> PowerLogIcons.Hisab
                    PowerLogTab.Settings -> PowerLogIcons.Settings
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) },
                        ),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isSelected) NavActivePill else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Preview(name = "PowerLog 5-Tab App", showSystemUi = true, device = "spec:width=412dp,height=915dp,dpi=420")
@Composable
private fun PowerLogAppPreview() {
    PowerLogTheme {
        HomeScreen()
    }
}
