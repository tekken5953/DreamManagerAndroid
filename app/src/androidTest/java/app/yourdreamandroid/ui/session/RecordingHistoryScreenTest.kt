package app.yourdreamandroid.ui.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import app.yourdreamandroid.data.RecordingSession
import app.yourdreamandroid.domain.session.RecordingStatistics
import app.yourdreamandroid.ui.theme.YourDreamAndroidTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class RecordingHistoryScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun openZeroTimeDetailAndReturn() {
        val session = RecordingSession("test", "process", 1000, p90Dbfs = -40.0,
            inputRoute = "mic", status = "COMPLETED")
        val result = SessionResult(session, RecordingStatistics.calculate(0, emptyList(), emptyList()))
        var selected by mutableStateOf<String?>(null)
        var deleted: String? = null
        compose.setContent {
            YourDreamAndroidTheme {
                RecordingHistoryScreen(RecordLoad.Loaded(listOf(session)), selected,
                    RecordLoad.Loaded(result), { selected = it }, { selected = null },
                    onDelete = { deleted = it })
            }
        }
        compose.onNodeWithText("녹음 완료").performClick()
        compose.onNodeWithText("코골이 의심 횟수 0건").assertExists()
        compose.onNodeWithText("시간당 횟수 데이터 부족 (최소 1시간 필요)").assertExists()
        compose.onNodeWithText("평균 반복 간격 계산 불가").assertExists()
        compose.onNodeWithText("기록 삭제").performScrollTo().performClick()
        compose.onNodeWithText("취소").performClick()
        assertEquals(null, deleted)
        compose.onNodeWithText("기록 삭제").performScrollTo().performClick()
        compose.onNodeWithText("삭제").performClick()
        assertEquals(session.id, deleted)
        compose.onNode(hasScrollAction()).performScrollToIndex(0)
        compose.onNodeWithContentDescription("뒤로").performClick()
        compose.onNodeWithText("녹음 기록").assertExists()
    }
}
