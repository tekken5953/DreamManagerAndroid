package app.yourdreamandroid

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.yourdreamandroid.ui.theme.Midnight
import app.yourdreamandroid.ui.theme.Twilight
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import app.yourdreamandroid.data.RecordingRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourdreamandroid.data.CalibrationStore
import app.yourdreamandroid.ui.environment.CalibrationSaveStatus
import app.yourdreamandroid.ui.environment.EnvironmentScreen
import app.yourdreamandroid.ui.environment.EnvironmentViewModel
import app.yourdreamandroid.ui.session.SessionScreen
import app.yourdreamandroid.ui.session.MicrophonePermissionScreen
import app.yourdreamandroid.ui.session.RecordingScreen
import app.yourdreamandroid.domain.session.SessionState
import app.yourdreamandroid.ui.session.SessionViewModel
import app.yourdreamandroid.ui.session.RecordingHistoryScreen
import app.yourdreamandroid.ui.session.DeleteStatus
import app.yourdreamandroid.ui.session.PermissionAccess
import app.yourdreamandroid.ui.theme.YourDreamAndroidTheme

class MainActivity : ComponentActivity() {
    private val environment by lazy { ViewModelProvider(this)[EnvironmentViewModel::class.java] }
    private val calibrationStore by lazy { CalibrationStore(applicationContext) }
    private val permissionHistory by lazy { getPreferences(MODE_PRIVATE) }
    private var microphoneAccess by mutableStateOf(PermissionAccess.Request)
    private var notificationAccess by mutableStateOf<PermissionAccess?>(null)
    private val microphoneLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshPermissions() }
    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshPermissions() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            try {
                RecordingRepository.get(applicationContext).recover()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 다음 기록 조회 또는 세션 시작에서 복구를 다시 시도한다.
            }
        }
        val viewModel = ViewModelProvider(this)[SessionViewModel::class.java]
        refreshPermissions()
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(0), navigationBarStyle = SystemBarStyle.dark(0))
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val savedCalibration by calibrationStore.saved.collectAsStateWithLifecycle(initialValue = null)
            var showEnvironment by rememberSaveable { mutableStateOf(false) }
            var showHistory by rememberSaveable { mutableStateOf(false) }
            var showRecording by rememberSaveable { mutableStateOf(state != SessionState.Ready) }
            val recordingVisible = showRecording || !state.canStart
            LaunchedEffect(state) {
                if (!state.canStart) showRecording = true
                if (state == SessionState.Ready) showRecording = false
            }
            var selectedRecord by rememberSaveable { mutableStateOf<String?>(null) }
            LaunchedEffect(selectedRecord) { viewModel.selectRecord(selectedRecord) }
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
                if (state.canStart) showRecording = false else moveTaskToBack(true)
            }
            YourDreamAndroidTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Midnight, Twilight))),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) { innerPadding ->
                    if (microphoneAccess != PermissionAccess.Granted && state.canStart) {
                        MicrophonePermissionScreen(microphoneAccess, {
                            requestPermission(Manifest.permission.RECORD_AUDIO, microphoneLauncher::launch)
                        }, modifier = Modifier.padding(innerPadding))
                    } else if (recordingVisible) {
                        val monitor by viewModel.monitor.collectAsStateWithLifecycle()
                        val result by viewModel.completedResult.collectAsStateWithLifecycle()
                        RecordingScreen(
                            state = state,
                            monitor = monitor,
                            notificationAccess = notificationAccess,
                            onNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    requestPermission(Manifest.permission.POST_NOTIFICATIONS, notificationLauncher::launch)
                                }
                            },
                            onStop = viewModel::stop,
                            onClose = { showRecording = false },
                            completedResult = result,
                            modifier = Modifier.padding(innerPadding),
                            splReference = savedCalibration?.splReference,
                        )
                    } else if (showHistory) {
                        val history by viewModel.history.collectAsStateWithLifecycle()
                        val detail by viewModel.selectedResult.collectAsStateWithLifecycle()
                        val deleteStatus by viewModel.deleteStatus.collectAsStateWithLifecycle()
                        LaunchedEffect(deleteStatus) {
                            if (deleteStatus == DeleteStatus.Deleted) selectedRecord = null
                        }
                        RecordingHistoryScreen(history, selectedRecord, detail, { selectedRecord = it }, closeHistory,
                            modifier = Modifier.padding(innerPadding), deleteStatus = deleteStatus,
                            onDelete = viewModel::deleteRecord)
                    } else if (showEnvironment) {
                        val environmentState by environment.state.collectAsStateWithLifecycle()
                        EnvironmentScreen(
                            state = environmentState,
                            onPrepareInputCheck = environment::prepareInputCheck,
                            onMeasure = { inputCheck ->
                                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    environment.measure(inputCheck)
                                } else {
                                    refreshPermissions()
                                    closeEnvironment()
                                }
                            },
                            onAdvance = environment::advance,
                            onCancelMeasurement = environment::cancelMeasurement,
                            onCancelInputCheck = environment::cancelInputCheck,
                            onClose = closeEnvironment,
                            onRestart = environment::reset,
                            savedCalibration = savedCalibration,
                            onSave = { environment.saveCalibration(calibrationStore::save, it) },
                            modifier = Modifier.padding(innerPadding),
                        )
                    } else {
                        SessionScreen(
                            onStart = {
                                refreshPermissions()
                                if (microphoneAccess == PermissionAccess.Granted) {
                                    savedCalibration?.let {
                                        showRecording = true
                                        viewModel.start(it)
                                    }
                                }
                            },
                            onEnvironment = { showEnvironment = true },
                            onHistory = { showHistory = true },
                            savedCalibration = savedCalibration,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 시스템 설정에서 바뀐 권한도 앱으로 돌아오면 반영한다.
        refreshPermissions()
    }

    override fun onStop() {
        // 화면 회전 중에는 측정을 유지하고, 백그라운드로 나가면 마이크 수집을 취소한다.
        if (!isChangingConfigurations) environment.cancelMeasurement()
        super.onStop()
    }

    private fun refreshPermissions() {
        microphoneAccess = permissionAccess(Manifest.permission.RECORD_AUDIO)
        notificationAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionAccess(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            null
        }
    }

    private fun permissionAccess(permission: String): PermissionAccess =
        PermissionAccess.from(
            granted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED,
            showRationale = shouldShowRequestPermissionRationale(permission),
            requestedBefore = permissionHistory.getBoolean(permission, false),
        )

    private fun requestPermission(permission: String, launch: (String) -> Unit) {
        when (permissionAccess(permission)) {
            PermissionAccess.Request, PermissionAccess.Retry -> {
                permissionHistory.edit().putBoolean(permission, true).apply()
                launch(permission)
            }
            PermissionAccess.Settings -> startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
            PermissionAccess.Granted -> refreshPermissions()
        }
    }
}
