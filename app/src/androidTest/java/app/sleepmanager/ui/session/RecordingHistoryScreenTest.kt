package app.sleepmanager.ui.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import app.sleepmanager.data.RecordingSession
import app.sleepmanager.domain.session.RecordingStatistics
import app.sleepmanager.ui.theme.SleepManagerTheme
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class RecordingHistoryScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun openZeroTimeDetailAndReturn() {
        val day = LocalDate.of(LocalDate.now().year, 12, 29)
        val start = day.atTime(2, 21).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val session = RecordingSession("test", "process", start, p90Dbfs = -40.0,
            inputRoute = "mic", status = "COMPLETED")
        val earlier = session.copy(id = "earlier", startedAtMs = start - 60_000, validMs = (7 * 60 + 52) * 60_000L)
        val result = SessionResult(session, RecordingStatistics.calculate(0, emptyList(), emptyList()))
        var selected by mutableStateOf<String?>(null)
        var deleted: String? = null
        compose.setContent {
            SleepManagerTheme {
                RecordingHistoryScreen(RecordLoad.Loaded(listOf(session, earlier)), selected,
                    RecordLoad.Loaded(result), { selected = it }, { selected = null },
                    onDelete = { deleted = it })
            }
        }
        compose.onNodeWithText("12월 29일").assertExists()
        compose.onNodeWithText("7시간 52분").assertExists()
        compose.onNodeWithText("0초").assertExists()
        compose.onNodeWithText("오전 2:21 시작").performClick()
        compose.onNodeWithText("녹음 완료").assertExists()
        compose.onNodeWithContentDescription("코골이 의심 횟수 0건").assertExists()
        compose.onNodeWithText("평균 발생 간격").assertDoesNotExist()
        compose.onNodeWithText("상세 통계 보기").performScrollTo().performClick()
        compose.onNodeWithText("평균 발생 간격").assertDoesNotExist()
        compose.onNodeWithContentDescription("평균 발생 간격 설명").assertDoesNotExist()
        compose.onNodeWithText("평균 발생 간격은", substring = true).assertDoesNotExist()
        compose.onNode(hasText("코골이 의심") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("데이터 부족 (최소 1시간 필요)").assertExists()
        compose.onNodeWithText("평균 발생 간격").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("평균 발생 간격 설명").performScrollTo().performClick()
        compose.onNodeWithText("평균 발생 간격은", substring = true).assertExists()
        compose.onNode(hasText("확인") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("평균 발생 간격은", substring = true).assertDoesNotExist()
        compose.onNode(hasText("코골이 의심") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("평균 발생 간격").assertDoesNotExist()
        compose.onNodeWithContentDescription("평균 발생 간격 설명").assertDoesNotExist()
        compose.onNodeWithText("상세 통계 접기").performScrollTo().performClick()
        compose.onNodeWithText("평균 발생 간격").assertDoesNotExist()
        compose.onNodeWithContentDescription("기록 삭제").assertIsDisplayed().performClick()
        compose.onNodeWithText("취소").performClick()
        assertEquals(null, deleted)
        compose.onNodeWithContentDescription("기록 삭제").assertIsDisplayed().performClick()
        compose.onNode(hasText("삭제") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(session.id, deleted)
        compose.onNode(hasScrollAction()).performScrollToIndex(0)
        compose.onNodeWithContentDescription("뒤로").performClick()
        compose.onNodeWithText("녹음 기록").assertExists()
    }
}
