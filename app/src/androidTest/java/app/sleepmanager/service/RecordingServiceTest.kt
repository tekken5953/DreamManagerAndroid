package app.sleepmanager.service

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import app.sleepmanager.MainActivity
import app.sleepmanager.R
import app.sleepmanager.audio.PcmCapture
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.data.RecordingRepository
import app.sleepmanager.data.RecordingDatabase
import app.sleepmanager.ui.session.PermissionAccess
import app.sleepmanager.ui.session.SessionScreen
import app.sleepmanager.ui.session.RecordingScreen
import app.sleepmanager.ui.session.SessionViewModel
import app.sleepmanager.ui.theme.SleepManagerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class RecordingServiceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>(
        effectContext = StandardTestDispatcher(),
    )
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val notifications get() = context.getSystemService(NotificationManager::class.java)

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private fun grantPermissions() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun route() = runBlocking {
        withTimeout(10_000) { requireNotNull(PcmCapture().frames().first { it.inputRoute != null }.inputRoute) }
    }

    private fun start(input: String) {
        val calibration = requireNotNull(Calibration.from(-119.0, input))
        val activity = compose.activity
        val notificationAccess = if (Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) PermissionAccess.Granted else PermissionAccess.Retry
        compose.setContent {
            val model = remember { ViewModelProvider(activity)[SessionViewModel::class.java] }
            val state by model.state.collectAsStateWithLifecycle()
            val result by model.completedResult.collectAsStateWithLifecycle()
            val monitor by model.monitor.collectAsStateWithLifecycle()
            val deleteStatus by model.completedDeleteStatus.collectAsStateWithLifecycle()
            var recordingVisible by remember { mutableStateOf(false) }
            SleepManagerTheme {
                if (recordingVisible) {
                    RecordingScreen(state, monitor, notificationAccess, {}, model::stop,
                        { recordingVisible = false }, result, deleteStatus = deleteStatus,
                        onDelete = model::deleteCompletedRecord)
                } else {
                    SessionScreen({ recordingVisible = true; model.start(calibration) }, {}, {}, savedCalibration = calibration)
                }
            }
        }
        compose.onNodeWithText(context.getString(R.string.permission_notification_explanation)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.session_start)).performScrollTo().performClick()
    }

    private fun awaitCleanup(expected: SessionState) {
        compose.waitUntil(10_000) {
            RecordingService.state.value == expected && notifications.activeNotifications.none { it.id == 12 } &&
                recordingServiceGone()
        }
        assertTrue(recordingServiceGone())
        assertTrue(route().isNotEmpty())
    }

    private fun recordingServiceGone(): Boolean =
        shell("dumpsys activity service ${context.packageName}/.service.RecordingService").contains("No services match:")

    @Test fun appStopReleasesMicrophone() {
        grantPermissions()
        val repository = RecordingRepository.get(context)
        val existing = runBlocking { repository.sessions().first().map { it.id }.toSet() }
        start(route())
        compose.waitUntil(10_000) { notifications.activeNotifications.any { it.id == 12 } }
        compose.waitUntil(10_000) {
            shell("dumpsys activity service ${context.packageName}/.service.RecordingService")
                .let { Regex("frames=(\\d+)").find(it)?.groupValues?.get(1)?.toLong() ?: 0L } >= 20
        }
        compose.onNodeWithContentDescription(context.getString(R.string.recording_graph_description)).assertExists()
        compose.onNodeWithText(context.getString(R.string.recording_elapsed)).assertExists()
        assertTrue(RecordingService.monitor.value.levels.isNotEmpty())
        assertTrue(RecordingService.monitor.value.elapsedMs >= 1000)
        compose.onNodeWithText(context.getString(R.string.session_stop)).performClick()
        awaitCleanup(SessionState.Completed)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription("코골이 의심 횟수", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        runBlocking {
            val saved = repository.sessions().first().single { it.id !in existing }
            assertEquals("COMPLETED", saved.status)
            assertTrue(saved.validMs >= 2000)
            assertNotNull(saved.endedAtMs)
        }
        compose.onNodeWithContentDescription(context.getString(R.string.history_delete)).performClick()
        compose.onNodeWithText(context.getString(R.string.history_cancel)).performClick()
        assertEquals(SessionState.Completed, RecordingService.state.value)
        compose.onNodeWithContentDescription(context.getString(R.string.history_delete)).performClick()
        compose.onNode(hasText(context.getString(R.string.history_delete_action)) and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(10_000) { RecordingService.state.value == SessionState.Ready }
        runBlocking { assertTrue(repository.sessions().first().all { it.id in existing }) }
    }

    @Test fun routeChangeReleasesMicrophone() {
        grantPermissions()
        start("unavailable-input")
        awaitCleanup(SessionState.Error)
    }

    @Test fun failedFinalCommitReleasesMicrophoneAndRecovers() {
        grantPermissions()
        val repository = RecordingRepository.get(context)
        val existing = runBlocking { repository.sessions().first().map { it.id }.toSet() }
        start(route())
        waitForFrames(110)
        val id = runBlocking { repository.sessions().first().single { it.id !in existing }.id }
        val database = RecordingDatabase.get(context)
        try {
            // 테스트 세션의 최종 저장에만 SQLite 오류를 주입한다.
            runBlocking(Dispatchers.IO) {
                database.openHelper.writableDatabase.execSQL("""
                    CREATE TRIGGER test_fail_finish BEFORE UPDATE ON sessions
                    WHEN OLD.id = '$id' AND NEW.status = 'COMPLETED'
                    BEGIN SELECT RAISE(FAIL, 'test final write failure'); END
                """.trimIndent())
            }
            compose.onNodeWithText(context.getString(R.string.session_stop)).performClick()
            awaitCleanup(SessionState.Error)
            val saved = runBlocking { repository.sessions().first().single { it.id == id } }
            assertEquals("INTERRUPTED", saved.status)
            assertTrue(saved.validMs >= 10_000)
            assertNotNull(saved.endedAtMs)
        } finally {
            runBlocking(Dispatchers.IO) {
                database.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS test_fail_finish")
                repository.delete(id)
            }
        }
    }

    @Test fun notificationStopAndDuplicateStop() {
        grantPermissions()
        val repository = RecordingRepository.get(context)
        val existing = runBlocking { repository.sessions().first().map { it.id }.toSet() }
        start(route())
        waitForFrames(20)
        val notification = notifications.activeNotifications.single { it.id == 12 }.notification
        val action = notification.actions.single().actionIntent
        assertTrue(action.isActivity)
        instrumentation.runOnMainSync {
            val collapsed = requireNotNull(notification.contentView).apply(context, FrameLayout(context))
            val stop = requireNotNull(collapsed.findViewById<ImageButton>(R.id.notification_stop))
            assertEquals(View.VISIBLE, stop.visibility)
            assertEquals(context.getString(R.string.session_stop), stop.contentDescription.toString())
            assertTrue(stop.performClick())
        }
        action.send()
        awaitCleanup(SessionState.Completed)
        compose.waitUntil(10_000) {
            var appResumed = false
            instrumentation.runOnMainSync {
                appResumed = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .any { it is MainActivity }
            }
            appResumed
        }
        val resultTitle = context.getString(R.string.session_result)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(resultTitle).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithText(resultTitle).assertIsDisplayed()
        runBlocking {
            val saved = repository.sessions().first().single { it.id !in existing }
            assertEquals("COMPLETED", saved.status)
            assertEquals(saved.id, RecordingService.completedSessionId.value)
            repository.delete(saved.id)
        }
    }

    @Test fun appStopWithoutNotificationPermission() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("notificationDenied") == "true")
        assumeTrue(Build.VERSION.SDK_INT >= 33)
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS))
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        val repository = RecordingRepository.get(context)
        val existing = runBlocking { repository.sessions().first().map { it.id }.toSet() }
        try {
            start(route())
            waitForFrames(20)
            compose.onNodeWithText(context.getString(R.string.permission_notification_explanation)).assertExists()
            compose.onNodeWithText(context.getString(R.string.session_stop)).performScrollTo().performClick()
            awaitCleanup(SessionState.Completed)
            runBlocking {
                val saved = repository.sessions().first().single { it.id !in existing }
                assertEquals("COMPLETED", saved.status)
                repository.delete(saved.id)
            }
        } finally {
            grantPermissions()
        }
    }

    private fun waitForFrames(minimum: Long) = compose.waitUntil(25_000) {
        Regex("frames=(\\d+)").find(shell("dumpsys activity service ${context.packageName}/.service.RecordingService"))
            ?.groupValues?.get(1)?.toLong()?.let { it >= minimum } == true
    }

    // 호스트 adb가 실제 프로세스 종료 또는 권한 회수를 수행하는 동안 실행한다.
    @Test fun waitForExternalInterruption() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("externalInterruption") == "true")
        grantPermissions()
        val repository = RecordingRepository.get(context)
        val existing = runBlocking { repository.sessions().first().map { it.id }.toSet() }
        start(route())
        waitForFrames(110)
        val session = runBlocking { repository.sessions().first().single { it.id !in existing } }
        assertTrue(session.validMs >= 10_000)
        val marker = android.os.Bundle().apply { putString("interruptedSessionId", session.id) }
        instrumentation.sendStatus(2, marker)
        Thread.sleep(60_000)
        fail("호스트가 프로세스를 종료하지 않았습니다.")
    }

    @Test fun verifyExternalInterruption() {
        val id = InstrumentationRegistry.getArguments().getString("interruptedSessionId")
        assumeTrue(id != null)
        val repository = RecordingRepository.get(context)
        runBlocking {
            val saved = repository.sessions().first().single { it.id == id }
            assertEquals("INTERRUPTED", saved.status)
            assertTrue(saved.validMs >= 10_000)
            assertNotNull(saved.endedAtMs)
            assertEquals(SessionState.Ready, RecordingService.state.value)
            assertTrue(notifications.activeNotifications.none { it.id == 12 })
            repository.delete(saved.id)
        }
        assertTrue(recordingServiceGone())
        grantPermissions()
        assertTrue(route().isNotEmpty())
    }

    @Test fun externalCallStopsRecording() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("externalCall") == "true")
        grantPermissions()
        val repository = RecordingRepository.get(context)
        val existing = runBlocking { repository.sessions().first().map { it.id }.toSet() }
        start(route())
        waitForFrames(20)
        instrumentation.sendStatus(2, android.os.Bundle().apply { putString("callReady", "true") })
        compose.waitUntil(45_000) { RecordingService.state.value == SessionState.Error }
        compose.waitUntil(10_000) { notifications.activeNotifications.none { it.id == 12 } }
        runBlocking {
            val saved = repository.sessions().first().single { it.id !in existing }
            assertEquals("ERROR", saved.status)
            repository.delete(saved.id)
        }
    }

    @Test fun screenOffForTenMinutesThenNotificationStop() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("screenOffTest") == "true")
        grantPermissions()
        start(route())
        compose.waitUntil(10_000) { notifications.activeNotifications.any { it.id == 12 } }
        val power = context.getSystemService(PowerManager::class.java)
        fun counters(): List<Long> {
            val dump = shell("dumpsys activity service ${context.packageName}/.service.RecordingService")
            return requireNotNull(Regex("frames=(\\d+) missing=(\\d+) inferences=(\\d+)").find(dump)) { dump }
                .groupValues.drop(1).map(String::toLong)
        }
        try {
            shell("input keyevent KEYCODE_SLEEP")
            compose.waitUntil(10_000) { !power.isInteractive }
            var previous = counters()
            repeat(10) {
                val until = SystemClock.elapsedRealtime() + 60_000
                while (SystemClock.elapsedRealtime() < until) Thread.sleep(500)
                assertFalse(power.isInteractive)
                val current = counters()
                assertTrue("PCM: $previous -> $current", current[0] - previous[0] >= 540)
                assertEquals(previous[1], current[1])
                assertTrue("YAMNet: $previous -> $current", current[2] > previous[2])
                previous = current
            }
            notifications.activeNotifications.single { it.id == 12 }.notification.actions.single().actionIntent.send()
            awaitCleanup(SessionState.Completed)
        } finally {
            shell("input keyevent KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")
            instrumentation.runOnMainSync { RecordingService.stop(context) }
        }
    }
}
