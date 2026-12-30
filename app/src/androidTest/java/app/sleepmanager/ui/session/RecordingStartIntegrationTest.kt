package app.sleepmanager.ui.session

import android.Manifest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import app.sleepmanager.MainActivity
import app.sleepmanager.R
import app.sleepmanager.audio.PcmCapture
import app.sleepmanager.audio.encodeClip
import app.sleepmanager.data.*
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.session.PlaybackStatus
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.service.RecordingService
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RecordingStartIntegrationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun firstConsentAndMediaWarningCancelAndConfirm() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        val preferences = ClipPreferences.get(context)
        val calibrationStore = CalibrationStore(context)
        val repository = RecordingRepository.get(context)
        val oldChoice = runBlocking { preferences.read() }
        val oldCalibration = runBlocking { calibrationStore.saved.first() }
        val existing = runBlocking { repository.sessions().first().map { it.id }.toSet() }
        val mediaFile = File.createTempFile("test-media", ".m4a", context.cacheDir)
        var media: MediaPlayer? = null
        try {
            runBlocking {
                val route = withTimeout(10_000) { requireNotNull(PcmCapture().frames().first { it.inputRoute != null }.inputRoute) }
                calibrationStore.save(requireNotNull(Calibration.from(-40.0, route)))
                preferences.save(null)
                withContext(Dispatchers.IO) { encodeClip(ShortArray(160_000), mediaFile) }
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                if (RecordingService.state.value != SessionState.Ready) {
                    compose.onNodeWithContentDescription("뒤로").performClick()
                }
                instrumentation.runOnMainSync {
                    media = MediaPlayer().apply {
                        setDataSource(mediaFile.path)
                        prepare()
                        isLooping = true
                        start()
                    }
                }
                compose.waitUntil(5000) { context.getSystemService(AudioManager::class.java).isMusicActive }
                compose.onNodeWithText("수면 녹음 시작").performScrollTo().performClick()
                compose.onNodeWithText(context.getString(R.string.recording_position_hint)).assertExists()
                compose.onNodeWithText("저장된 보정 기준이 있습니다.").assertExists()
                compose.onNodeWithText("감지 시작").assertExists()
                compose.onNodeWithText(context.getString(R.string.recording_level, -34.0)).assertExists()
                compose.onNodeWithText("감지 종료").assertExists()
                compose.onNodeWithText(context.getString(R.string.recording_level, -37.0)).assertExists()
                compose.onNodeWithText("감지 소리 저장").assertExists()
                compose.onNodeWithText("시작 시 선택").assertExists()
                compose.onNodeWithText("녹음 경과 시간").assertDoesNotExist()
                compose.onNodeWithContentDescription("최근 12초 동안 측정한 상대 음량 그래프").assertDoesNotExist()
                compose.onNodeWithText("녹음 시작").performScrollTo().performClick()
                compose.onNodeWithText("감지된 소리를 저장할까요?").assertExists()
                compose.onNodeWithText(context.getString(R.string.clip_consent_message)).assertExists()
                compose.onNodeWithText(context.getString(R.string.clip_consent_listen)).assertExists()
                compose.onNodeWithText(context.getString(R.string.clip_consent_privacy)).assertExists()
                compose.onNodeWithText(context.getString(R.string.clip_consent_limits)).assertExists()
                compose.onNodeWithText(context.getString(R.string.clip_consent_change)).assertExists()
                compose.onNodeWithText("저장하지 않음").performClick()
                compose.onNodeWithText("잠꼬대 감지 정확도 안내").assertExists()
                compose.onNodeWithText("취소").performClick()
                assertTrue(RecordingService.state.value.canStart)
                assertEquals(false, runBlocking { preferences.read() })
                compose.onNodeWithText("꺼짐").assertExists()
                compose.onNodeWithText("녹음 시작").performClick()
                compose.onNodeWithText("그대로 녹음").performClick()
                compose.waitUntil(10_000) { RecordingService.state.value == SessionState.Recording }
                compose.onNodeWithText("녹음 종료").performScrollTo().performClick()
                compose.waitUntil(10_000) { RecordingService.state.value == SessionState.Completed }
                val result = runBlocking { repository.sessions().first().single { it.id !in existing } }
                assertFalse(result.clipsEnabled)
                assertEquals(PlaybackStatus.ACTIVE, result.playbackAtStart)
                assertEquals(true, result.speechAnalysisEnabled)
                assertTrue(runBlocking { requireNotNull(repository.detail(result.id).first()).clips.isEmpty() })
                compose.onNodeWithText("녹음 시작 시 미디어가 재생 중이었습니다.", substring = true).assertExists()
            }
        } finally {
            instrumentation.runOnMainSync {
                media?.release()
                RecordingService.stop(context)
            }
            runBlocking {
                withTimeoutOrNull(10_000) { RecordingService.state.first { it.canStart } }
                repository.sessions().first().filter { it.id !in existing }.forEach { repository.delete(it.id) }
                preferences.save(oldChoice)
                calibrationStore.save(oldCalibration)
            }
            mediaFile.delete()
        }
    }
}
