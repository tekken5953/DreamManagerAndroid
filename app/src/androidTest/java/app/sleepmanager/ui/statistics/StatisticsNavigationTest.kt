package app.sleepmanager.ui.statistics

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.sleepmanager.MainActivity
import app.sleepmanager.R
import app.sleepmanager.data.CalibrationStore
import app.sleepmanager.data.RecordingDatabase
import app.sleepmanager.data.RecordingSession
import app.sleepmanager.data.RecordingStatus
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.session.StatisticsPeriod
import app.sleepmanager.domain.session.StatisticsPeriodType
import app.sleepmanager.service.RecordingService
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class StatisticsNavigationTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dao = RecordingDatabase.get(context).recordings()

    @Test fun homeSingleMultipleExcludedDeletionAndRotation() {
        grantPermissions()
        val zone = ZoneId.systemDefault()
        val monday = StatisticsPeriod.containing(StatisticsPeriodType.WEEK, LocalDate.now(zone)).previous().range.start
        val ids = List(4) { UUID.randomUUID().toString() }
        val hour = 3_600_000L
        fun seed(index: Int, day: Long, startHour: Int, valid: Long) = RecordingSession(
            ids[index], "test", monday.plusDays(day).atTime(startHour, 0).atZone(zone).toInstant().toEpochMilli(),
            elapsedMs = valid, validMs = valid, p90Dbfs = -40.0, inputRoute = "mic", status = RecordingStatus.COMPLETED,
        )
        try {
            runBlocking {
                listOf(seed(0, 0, 1, hour), seed(1, 1, 2, hour), seed(2, 1, 3, 2 * hour),
                    seed(3, 2, 4, hour / 2)).forEach { dao.insertSession(it) }
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                openStatistics()
                compose.onNodeWithContentDescription("이전 기간").performClick()
                selectMonday()
                openSelectedDetail()
                waitText("기록 상세")
                scenario.recreate()
                waitText("기록 상세")
                back()
                waitText("통계")
                rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
                waitText("통계")
                scrollTo(hasText("기록 상세") and hasClickAction())
                rotate(scenario, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
                waitText("통계")
                openSelectedDetail()
                waitText("기록 상세")
                compose.waitUntil(5000) { compose.onAllNodesWithContentDescription("기록 삭제").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithContentDescription("기록 삭제").performClick()
                compose.onNode(hasText("삭제") and hasAnyAncestor(isDialog())).performClick()
                waitText("통계")
                scrollTo(hasText("선택 해제"))
                compose.onNodeWithText("기록 상세").assertDoesNotExist()
                moveDate(1)
                openSelectedDetail()
                waitText("선택일 녹음 기록")
                compose.onNodeWithText("오전 3:00 시작").performClick()
                waitText("기록 상세")
                back()
                waitText("선택일 녹음 기록")
                compose.onNodeWithText("오전 2:00 시작").assertExists()
                back()
                waitText("통계")
                moveDate(1)
                scrollTo(hasText("선택 해제"))
                compose.onAllNodes(hasText("1시간 미만 녹음 1건 제외") and hasClickAction())[0].performClick()
                waitText("제외된 녹음 기록")
                compose.onNodeWithText("오전 4:00 시작").assertExists()
                compose.onNodeWithText("오전 2:00 시작").assertDoesNotExist()
                back()
                waitText("통계")
                back()
                compose.onNodeWithText("녹음 기록").assertExists()
            }
        } finally {
            runBlocking { ids.forEach { dao.delete(it) } }
        }
    }

    @Test fun emptyPeriodUsesExistingPreparationAndCalibrationCheck() {
        grantPermissions()
        val store = CalibrationStore(context)
        val original = runBlocking { store.saved.first() }
        try {
            runBlocking { store.save(null) }
            ActivityScenario.launch(MainActivity::class.java).use {
                openStatistics()
                repeat(8) { compose.onNodeWithContentDescription("이전 기간").performClick() }
                waitText("녹음 기록이 없습니다")
                compose.onNodeWithText("수면 녹음 시작하기").performClick()
                waitText(context.getString(R.string.session_calibration_required_message))
                compose.onNodeWithText("확인").performClick()
                waitText(context.getString(R.string.environment_title))
                back()
                waitText("통계")
                runBlocking { store.save(requireNotNull(Calibration.from(-40.0, "mic"))) }
                compose.waitForIdle()
                compose.onNodeWithText("수면 녹음 시작하기").performClick()
                waitText(context.getString(R.string.recording_position_hint))
                assertTrue(RecordingService.state.value.canStart)
                back()
                waitText("통계")
            }
        } finally {
            runBlocking { store.save(original) }
        }
    }

    private fun grantPermissions() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun openStatistics() {
        if (RecordingService.state.value.canStart && RecordingService.state.value != app.sleepmanager.domain.session.SessionState.Ready) {
            back()
        }
        compose.onNodeWithText("통계").performScrollTo().performClick()
        waitText("통계")
    }

    private fun selectMonday() {
        scrollTo(hasContentDescription("녹음 통계"))
        compose.onNodeWithContentDescription("녹음 통계").performTouchInput { click(Offset(1f, centerY)) }
    }

    private fun moveDate(direction: Int) {
        scrollTo(hasContentDescription("녹음 통계"))
        val actions = compose.onNodeWithContentDescription("녹음 통계").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { assertTrue(actions[if (direction < 0) 0 else 1].action()) }
    }

    private fun openSelectedDetail() {
        scrollTo(hasText("기록 상세") and hasClickAction())
        compose.onNode(hasText("기록 상세") and hasClickAction()).performClick()
    }

    private fun scrollTo(matcher: SemanticsMatcher) {
        compose.waitUntil(5000) { compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasScrollAction()).performScrollToNode(matcher)
    }

    private fun waitText(text: String) {
        compose.waitUntil(5000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun back() = compose.onNodeWithContentDescription("뒤로").performClick()

    private fun rotate(scenario: ActivityScenario<MainActivity>, requested: Int, expected: Int) {
        scenario.onActivity { it.requestedOrientation = requested }
        compose.waitUntil(10_000) {
            var orientation = Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { orientation = it.resources.configuration.orientation }
            orientation == expected
        }
    }
}
