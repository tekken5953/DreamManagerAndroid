package app.sleepmanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import app.sleepmanager.ui.session.RecordingScreen
import app.sleepmanager.ui.session.SessionScreen
import app.sleepmanager.ui.session.SessionViewModel
import app.sleepmanager.ui.theme.Midnight
import app.sleepmanager.ui.theme.Twilight
import app.sleepmanager.ui.theme.SleepManagerTheme

@Composable
internal fun SleepManagerScreen(
    viewModel: SessionViewModel,
    environment: EnvironmentViewModel,
    calibrationStore: CalibrationStore,
    permissions: ActivityPermissionController,
    appInfo: AppInfoViewModel,
    onMoveToBackground: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permissionState by permissions.state.collectAsStateWithLifecycle()
    val microphoneAccess = permissionState.microphone
    val notificationAccess = permissionState.notification
    val savedCalibration by calibrationStore.saved.collectAsStateWithLifecycle(initialValue = null)
    var showEnvironment by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showAppInfo by rememberSaveable { mutableStateOf(false) }
    var showRecording by rememberSaveable { mutableStateOf(state != SessionState.Ready) }
    var preparingRecording by rememberSaveable { mutableStateOf(false) }
    var showCalibrationRequired by rememberSaveable { mutableStateOf(false) }
    val recordingVisible = showRecording || !state.canStart
    LaunchedEffect(state) {
        if (!state.canStart) showRecording = true
    }
    var selectedRecord by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedRecord) { viewModel.selectRecord(selectedRecord) }
    val page = when {
        microphoneAccess != PermissionAccess.Granted && state.canStart -> MainPage.Permission
        recordingVisible -> MainPage.Recording
        showHistory -> MainPage.History
        showEnvironment -> MainPage.Environment
        showAppInfo -> MainPage.AppInfo
        else -> MainPage.Home
    }
    val pageKey = if (page == MainPage.History) selectedRecord else null
    val entrance = remember(page, pageKey) { Animatable(0f) }
    LaunchedEffect(page, pageKey) { entrance.animateTo(1f, tween(220)) }
    val closeHistory: () -> Unit = {
        if (viewModel.deleteStatus.value != DeleteStatus.Deleting) {
            if (selectedRecord != null) selectedRecord = null else showHistory = false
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
    BackHandler(enabled = recordingVisible && (microphoneAccess == PermissionAccess.Granted || !state.canStart)) {
        if (state.canStart) showRecording = false else onMoveToBackground()
    }
    SleepManagerTheme {
        if (showCalibrationRequired) {
            AlertDialog(
                onDismissRequest = { showCalibrationRequired = false },
                title = { Text(stringResource(R.string.environment_title)) },
                text = { Text(stringResource(R.string.session_calibration_required_message)) },
                confirmButton = {
                    TextButton(onClick = { showCalibrationRequired = false }) {
                        Text(stringResource(R.string.session_confirm))
                    }
                },
            )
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
                        modifier = pageModifier,
                        onStart = savedCalibration?.let { calibration ->
                            {
                                if (permissions.refresh().microphone == PermissionAccess.Granted) {
                                    preparingRecording = false
                                    viewModel.start(calibration)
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
                        if (deleteStatus == DeleteStatus.Deleted) selectedRecord = null
                    }
                    RecordingHistoryScreen(history, selectedRecord, detail, { selectedRecord = it }, closeHistory,
                        modifier = pageModifier, deleteStatus = deleteStatus,
                        onDelete = viewModel::deleteRecord)
                }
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
                        onStart = {
                            if (permissions.refresh().microphone == PermissionAccess.Granted) {
                                if (savedCalibration != null) {
                                    preparingRecording = true
                                    showRecording = true
                                } else {
                                    showCalibrationRequired = true
                                }
                            }
                        },
                        onEnvironment = { showEnvironment = true },
                        onHistory = { showHistory = true },
                        onAppInfo = { showAppInfo = true },
                        savedCalibration = savedCalibration,
                        modifier = pageModifier
                    )
                }
            }
        }
    }
}

private enum class MainPage { Permission, Recording, History, Environment, AppInfo, Home }
