package app.sleepmanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import app.sleepmanager.ui.session.ClipDialog
import app.sleepmanager.ui.session.ClipPanel
import app.sleepmanager.R
import app.sleepmanager.data.CalibrationStore
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.ui.environment.CalibrationSaveStatus
import app.sleepmanager.ui.environment.EnvironmentScreen
import app.sleepmanager.ui.environment.EnvironmentViewModel
import app.sleepmanager.ui.info.AppInfoScreen
import app.sleepmanager.ui.info.AppInfoViewModel
import app.sleepmanager.ui.session.ActivityPermissionController
import app.sleepmanager.ui.session.DeleteStatus
import app.sleepmanager.ui.session.StartupPermissionScreen
import app.sleepmanager.ui.session.PermissionAccess
import app.sleepmanager.ui.session.RecordingHistoryScreen
import app.sleepmanager.ui.session.RecordLoad
import app.sleepmanager.ui.session.RecordingScreen
import app.sleepmanager.ui.session.SessionScreen
import app.sleepmanager.ui.session.SessionViewModel
import app.sleepmanager.ui.theme.Midnight
import app.sleepmanager.ui.theme.NightDialog
import app.sleepmanager.ui.theme.Twilight
import app.sleepmanager.ui.theme.SleepManagerTheme
import app.sleepmanager.ui.statistics.StatisticsScreen
import app.sleepmanager.ui.statistics.StatisticsViewModel

@Composable
internal fun SleepManagerScreen(
    viewModel: SessionViewModel,
    environment: EnvironmentViewModel,
    calibrationStore: CalibrationStore,
    permissions: ActivityPermissionController,
    appInfo: AppInfoViewModel,
    statistics: StatisticsViewModel,
    onMoveToBackground: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pendingStart by viewModel.startWarning.collectAsStateWithLifecycle()
    val choice by viewModel.clipChoice.collectAsStateWithLifecycle()
    val notificationResult by viewModel.notificationResult.collectAsStateWithLifecycle()
    val completedDeleteStatus by viewModel.completedDeleteStatus.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val permissionState by permissions.state.collectAsStateWithLifecycle()
    val microphoneAccess = permissionState.microphone
    val notificationAccess = permissionState.notification
    val savedCalibration by calibrationStore.saved.collectAsStateWithLifecycle(initialValue = null)
    var showEnvironment by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showStatistics by rememberSaveable { mutableStateOf(false) }
    var statisticsHistory by rememberSaveable { mutableStateOf(StatisticsHistory.NONE) }
    var statisticsIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val statisticsListState = rememberLazyListState()
    var showAppInfo by rememberSaveable { mutableStateOf(false) }
    var showRecording by rememberSaveable { mutableStateOf(state != SessionState.Ready) }
    var preparingRecording by rememberSaveable { mutableStateOf(false) }
    var showCalibrationRequired by rememberSaveable { mutableStateOf(false) }
    val recordingVisible = showRecording || !state.canStart
    LaunchedEffect(state) {
        if (!state.canStart) showRecording = true
    }
    LaunchedEffect(notificationResult) {
        if (notificationResult) {
            showRecording = true
            preparingRecording = false
            viewModel.consumeNotificationResult()
        }
    }
    LaunchedEffect(completedDeleteStatus) {
        if (completedDeleteStatus == DeleteStatus.Deleted) {
            showRecording = false
            viewModel.consumeCompletedDeletion()
        }
    }
    var selectedRecord by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedRecord) { viewModel.selectRecord(selectedRecord) }
    val page = when {
        microphoneAccess != PermissionAccess.Granted && state.canStart -> MainPage.Permission
        recordingVisible -> MainPage.Recording
        showHistory -> MainPage.History
        showEnvironment -> MainPage.Environment
        showAppInfo -> MainPage.AppInfo
        showStatistics -> MainPage.Statistics
        else -> MainPage.Home
    }
    val pageKey = if (page == MainPage.History) selectedRecord else null
    LaunchedEffect(page, state) {
        if (page != MainPage.Recording || !state.canStart) viewModel.cancelStart()
    }
    LaunchedEffect(choice.dialog, page, savedCalibration) {
        if (choice.dialog == ClipDialog.FIRST_START && page != MainPage.Recording) viewModel.dismissClipDialog()
        if (choice.dialog == ClipDialog.CONTINUE_START) {
            val calibration = savedCalibration
            if (page != MainPage.Recording || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                permissions.refresh().microphone != PermissionAccess.Granted
            ) {
                viewModel.dismissClipDialog()
            } else if (calibration != null && viewModel.continueRecording(calibration)) {
                preparingRecording = false
            }
        }
    }
    val entrance = remember(page, pageKey) { Animatable(0f) }
    LaunchedEffect(page, pageKey) { entrance.animateTo(1f, tween(220)) }
    val closeHistory: () -> Unit = {
        if (viewModel.deleteStatus.value != DeleteStatus.Deleting) {
            if (selectedRecord != null && statisticsHistory != StatisticsHistory.DIRECT) {
                selectedRecord = null
            } else {
                selectedRecord = null
                showHistory = false
                statisticsHistory = StatisticsHistory.NONE
                statisticsIds = arrayListOf()
            }
        }
    }
    fun openStatisticsHistory(ids: List<String>, excluded: Boolean) {
        if (ids.isNotEmpty()) {
            statisticsIds = ArrayList(ids)
            statisticsHistory = when {
                excluded -> StatisticsHistory.EXCLUDED
                ids.size == 1 -> StatisticsHistory.DIRECT
                else -> StatisticsHistory.DAILY
            }
            selectedRecord = ids.singleOrNull().takeIf { statisticsHistory == StatisticsHistory.DIRECT }
            showHistory = true
        }
    }
    val requestPreparation: () -> Unit = {
        if (permissions.refresh().microphone == PermissionAccess.Granted) {
            if (savedCalibration != null) {
                preparingRecording = true
                showRecording = true
            } else {
                showCalibrationRequired = true
            }
        }
    }
    val closeEnvironment: () -> Unit = {
        if (environment.state.value.saveStatus != CalibrationSaveStatus.Saving) {
            environment.reset()
            showEnvironment = false
        }
    }
    BackHandler(enabled = showEnvironment && microphoneAccess == PermissionAccess.Granted && !recordingVisible, onBack = closeEnvironment)
    BackHandler(enabled = showHistory && microphoneAccess == PermissionAccess.Granted && !recordingVisible, onBack = closeHistory)
    BackHandler(enabled = page == MainPage.Statistics) { showStatistics = false }
    BackHandler(enabled = recordingVisible && (microphoneAccess == PermissionAccess.Granted || !state.canStart)) {
        if (state.canStart) {
            if (completedDeleteStatus != DeleteStatus.Deleting) showRecording = false
        } else onMoveToBackground()
    }
    SleepManagerTheme {
        if (choice.dialog == ClipDialog.FIRST_START || choice.dialog == ClipDialog.SETTINGS) {
            NightDialog(
                onDismissRequest = viewModel::dismissClipDialog,
                title = stringResource(R.string.clip_consent_title),
                icon = R.drawable.ic_shield,
                confirmLabel = stringResource(R.string.clip_enable),
                onConfirm = { viewModel.chooseClips(true) },
                dismissLabel = stringResource(R.string.clip_disable),
                onDismissButton = { viewModel.chooseClips(false) },
                actionsEnabled = !choice.busy,
            ) {
                Text(stringResource(R.string.clip_consent_message),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(R.string.clip_consent_listen))
                Text(stringResource(R.string.clip_consent_privacy))
                Text(stringResource(R.string.clip_consent_limits), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.clip_consent_change), style = MaterialTheme.typography.bodySmall)
                if (choice.failed) {
                    Text(stringResource(R.string.clip_setting_error), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (pendingStart != null && page == MainPage.Recording && state.canStart) {
            NightDialog(
                onDismissRequest = viewModel::cancelStart,
                title = stringResource(R.string.media_warning_title),
                icon = R.drawable.ic_wave,
                confirmLabel = stringResource(R.string.media_warning_continue),
                onConfirm = {
                    if (permissions.refresh().microphone != PermissionAccess.Granted) {
                        viewModel.cancelStart()
                    } else if (viewModel.confirmStart()) {
                        preparingRecording = false
                    }
                },
                dismissLabel = stringResource(R.string.history_cancel),
            ) {
                Text(stringResource(R.string.media_warning_message))
            }
        }
        if (showCalibrationRequired) {
            NightDialog(
                onDismissRequest = { showCalibrationRequired = false },
                title = stringResource(R.string.environment_title),
                icon = R.drawable.ic_tune,
                confirmLabel = stringResource(R.string.session_confirm),
                onConfirm = {
                    showCalibrationRequired = false
                    if (showStatistics) showEnvironment = true
                },
            ) {
                Text(stringResource(R.string.session_calibration_required_message))
            }
        }
        Scaffold(
            modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Midnight, Twilight))),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) { innerPadding ->
            val pageModifier = Modifier.padding(innerPadding).graphicsLayer {
                alpha = 0.55f + 0.45f * entrance.value
                translationY = 8.dp.toPx() * (1f - entrance.value)
            }
            when (page) {
                MainPage.Permission -> {
                    StartupPermissionScreen(microphoneAccess, notificationAccess, permissions::requestStartupPermissions, modifier = pageModifier)
                }
                MainPage.Recording -> {
                    val monitor by viewModel.monitor.collectAsStateWithLifecycle()
                    val result by viewModel.completedResult.collectAsStateWithLifecycle()
                    RecordingScreen(
                        state = if (preparingRecording && state.canStart) SessionState.Ready else state,
                        monitor = monitor,
                        notificationAccess = notificationAccess,
                        onNotificationPermission = permissions::requestNotification,
                        onStop = viewModel::stop,
                        onClose = { showRecording = false },
                        completedResult = result,
                        savedCalibration = savedCalibration,
                        clipChoice = choice,
                        deleteStatus = completedDeleteStatus,
                        onDelete = viewModel::deleteCompletedRecord,
                        clips = { ClipPanel(it, viewModel.clipPlayback) },
                        modifier = pageModifier,
                        onStart = savedCalibration?.takeUnless { choice.busy }?.let { calibration ->
                            {
                                if (permissions.refresh().microphone == PermissionAccess.Granted &&
                                    viewModel.requestRecording(calibration)
                                ) {
                                    preparingRecording = false
                                }
                            }
                        },
                    )
                }
                MainPage.History -> {
                    val history by viewModel.history.collectAsStateWithLifecycle()
                    val detail by viewModel.selectedResult.collectAsStateWithLifecycle()
                    val deleteStatus by viewModel.deleteStatus.collectAsStateWithLifecycle()
                    LaunchedEffect(deleteStatus) {
                        if (deleteStatus == DeleteStatus.Deleted) closeHistory()
                    }
                    val filteredHistory = if (history is RecordLoad.Loaded &&
                        (statisticsHistory == StatisticsHistory.DAILY || statisticsHistory == StatisticsHistory.EXCLUDED)
                    ) {
                        val ids = statisticsIds.toSet()
                        RecordLoad.Loaded((history as RecordLoad.Loaded).value.filter { it.id in ids })
                    } else history
                    val listTitle = stringResource(when (statisticsHistory) {
                        StatisticsHistory.DAILY -> R.string.period_day_records
                        StatisticsHistory.EXCLUDED -> R.string.period_excluded_list
                        else -> R.string.history_title
                    })
                    RecordingHistoryScreen(filteredHistory, selectedRecord, detail, { selectedRecord = it }, closeHistory,
                        modifier = pageModifier, deleteStatus = deleteStatus,
                        onDelete = viewModel::deleteRecord,
                        clips = { ClipPanel(it, viewModel.clipPlayback) },
                        listTitle = listTitle)
                }
                MainPage.Statistics -> StatisticsScreen(
                    statistics, onBack = { showStatistics = false }, onStartRecording = requestPreparation,
                    onOpenRecords = { openStatisticsHistory(it, excluded = false) },
                    onOpenExcludedRecords = { openStatisticsHistory(it, excluded = true) },
                    onOpenHistory = {
                        statisticsHistory = StatisticsHistory.ALL
                        statisticsIds = arrayListOf()
                        selectedRecord = null
                        showHistory = true
                    },
                    modifier = pageModifier, listState = statisticsListState,
                )
                MainPage.Environment -> {
                    val environmentState by environment.state.collectAsStateWithLifecycle()
                    EnvironmentScreen(
                        state = environmentState,
                        onContinueToEnvironment = environment::continueToEnvironment,
                        onMeasure = { inputCheck ->
                            if (permissions.hasMicrophonePermission()) {
                                environment.measure(inputCheck)
                            } else {
                                permissions.refresh()
                                closeEnvironment()
                            }
                        },
                        onAdvance = environment::advance,
                        onCancelMeasurement = environment::cancelMeasurement,
                        onCancelInputCheck = environment::cancelInputCheck,
                        onClose = closeEnvironment,
                        onRestart = environment::reset,
                        savedCalibration = savedCalibration,
                        onSave = { environment.saveCalibration(calibrationStore::save) },
                        modifier = pageModifier,
                    )
                }
                MainPage.AppInfo -> AppInfoScreen(appInfo, onClose = { showAppInfo = false }, modifier = pageModifier)
                MainPage.Home -> {
                    SessionScreen(
                        onStart = requestPreparation,
                        onEnvironment = { showEnvironment = true },
                        onHistory = { showHistory = true },
                        onStatistics = { showStatistics = true },
                        onAppInfo = { showAppInfo = true },
                        clipChoice = choice,
                        onClipSettings = viewModel::openClipSettings,
                        savedCalibration = savedCalibration,
                        modifier = pageModifier
                    )
                }
            }
        }
    }
}

private enum class MainPage { Permission, Recording, History, Environment, AppInfo, Statistics, Home }
private enum class StatisticsHistory { NONE, DIRECT, DAILY, EXCLUDED, ALL }
