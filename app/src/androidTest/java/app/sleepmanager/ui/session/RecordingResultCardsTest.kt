package app.sleepmanager.ui.session

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import app.sleepmanager.data.RecordingDetail
import app.sleepmanager.data.RecordingEvent
import app.sleepmanager.data.RecordingGap
import app.sleepmanager.data.RecordingSession
import app.sleepmanager.data.RecordingStatus
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.RecordingMonitor
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.ui.theme.SleepManagerTheme
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test

class RecordingResultCardsTest {
    @get:Rule val compose = createComposeRule()

    private val start = LocalDate.of(2026, 12, 29).atTime(23, 30).atZone(ZoneId.systemDefault())
    private val session = RecordingSession(
        "cards", "test", start.toInstant().toEpochMilli(), p90Dbfs = -40.0, inputRoute = "mic",
        status = RecordingStatus.COMPLETED, speechAnalysisEnabled = true,
    )

    private fun visible(text: String) {
        compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
    }

    private fun assertDetailsHidden() {
        compose.onNodeWithText("첫 감지").assertDoesNotExist()
        compose.onNodeWithText("시간대별 코골이 의심").assertDoesNotExist()
    }

    private fun expandDetails() {
        assertDetailsHidden()
        compose.onNodeWithText("상세 통계 보기").performScrollTo().performClick()
    }

    private fun collapseDetails() {
        compose.onNodeWithText("상세 통계 접기").performScrollTo().performClick()
        assertDetailsHidden()
    }

    @Test fun completedRecordingShowsFirstDetectionsAndGapsAcrossMidnight() {
        val minute = 60_000L
        fun event(offset: Long, type: NoiseType) =
            RecordingEvent(session.id, offset, offset + 500, type.name, -20.0, "test", 0.8f)
        val result = RecordingDetail(
            session.copy(elapsedMs = 165 * minute, validMs = 89 * minute),
            listOf(
                event(42_000, NoiseType.SUSPECTED_SNORING),
                event(30 * minute, NoiseType.SUSPECTED_SNORING),
                event(31 * minute, NoiseType.SUSPECTED_SNORING),
                event(75 * minute, NoiseType.SUSPECTED_SLEEP_TALKING),
            ),
            listOf(RecordingGap(session.id, 40 * minute, 41 * minute),
                RecordingGap(session.id, 90 * minute, 165 * minute)),
        ).result()
        compose.setContent {
            SleepManagerTheme {
                RecordingScreen(SessionState.Completed, RecordingMonitor(), null, {}, {}, {}, RecordLoad.Loaded(result))
            }
        }
        expandDetails()
        compose.onNodeWithText("누적 지속 시간").assertDoesNotExist()
        compose.onNode(hasText("코골이 의심") and hasClickAction()).performScrollTo().performClick()
        compose.onAllNodesWithText("누적 지속 시간").assertCountEquals(1)
        compose.onNode(hasText("잠꼬대 의심") and hasClickAction()).performScrollTo().performClick()
        compose.onAllNodesWithText("누적 지속 시간").assertCountEquals(2)
        compose.onNode(hasText("코골이 의심") and hasClickAction()).performScrollTo().performClick()
        compose.onAllNodesWithText("누적 지속 시간").assertCountEquals(1)
        visible("첫 감지")
        visible("42초 후")
        visible("1시간 15분 후")
        visible("다음 날 00:45")
        visible("시간대별 코골이 의심")
        visible("23:30~02:15")
        compose.onNodeWithText("23:30부터").assertDoesNotExist()
        compose.onNodeWithText("02:15까지").assertDoesNotExist()
        visible("1회")
        visible("다음 날")
        visible("00시")
        visible("2회")
        visible("일부 누락")
        compose.onAllNodesWithText("누락").assertCountEquals(2)
        compose.onNodeWithText("0회").assertDoesNotExist()
        collapseDetails()
    }

    @Test fun largeTextHistoryShowsZeroAndDisabledAnalysisForShortRecording() {
        val short = session.copy(elapsedMs = 20_000, validMs = 20_000, speechAnalysisEnabled = false)
        val result = RecordingDetail(short, emptyList(), emptyList()).result()
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                SleepManagerTheme {
                    RecordingHistoryScreen(RecordLoad.Loaded(listOf(short)), short.id, RecordLoad.Loaded(result), {}, {})
                }
            }
        }
        expandDetails()
        visible("첫 감지")
        visible("미감지")
        visible("분석 꺼짐")
        visible("시간대별 코골이 의심")
        visible("23시")
        visible("0회")
        visible("23:30:00~23:30:20")
        collapseDetails()
    }
}
