package app.sleepmanager

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import app.sleepmanager.data.CalibrationStore
import app.sleepmanager.data.RecordingRepository
import app.sleepmanager.ui.SleepManagerScreen
import app.sleepmanager.ui.info.AppInfoViewModel
import app.sleepmanager.ui.environment.EnvironmentViewModel
import app.sleepmanager.ui.session.ActivityPermissionController
import app.sleepmanager.ui.session.SessionViewModel
import app.sleepmanager.ui.statistics.StatisticsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val environment by lazy { ViewModelProvider(this)[EnvironmentViewModel::class.java] }
    private val calibrationStore by lazy { CalibrationStore(applicationContext) }
    private val permissions = ActivityPermissionController(this)
    private val viewModel by lazy { ViewModelProvider(this)[SessionViewModel::class.java] }
    private val statistics by lazy {
        ViewModelProvider(this, StatisticsViewModel.factory(RecordingRepository.get(applicationContext)))[StatisticsViewModel::class.java]
    }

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
        val appInfo = ViewModelProvider(this)[AppInfoViewModel::class.java]
        permissions.refresh()
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(0), navigationBarStyle = SystemBarStyle.dark(0))
        setContent {
            SleepManagerScreen(viewModel, environment, calibrationStore, permissions, appInfo, statistics) { moveTaskToBack(true) }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.handleNotificationStop(intent)
        // 시스템 설정에서 바뀐 권한도 앱으로 돌아오면 반영한다.
        permissions.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onStop() {
        // 화면 회전 중에는 측정을 유지하고, 백그라운드로 나가면 마이크 수집을 취소한다.
        if (!isChangingConfigurations) environment.cancelMeasurement()
        super.onStop()
    }
}
