package app.sleepmanager.ui.statistics

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import app.sleepmanager.data.StatisticsRecords
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.*
import app.sleepmanager.ui.theme.SleepManagerTheme
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test

class StatisticsReviewTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("Asia/Seoul")
    private val today = LocalDate.of(2026, 12, 31)
    private val hour = 3_600_000L

    @Test fun weeklyMonthlySelectionAndMetricAcrossRealComposeScreen() {
        show(sample())
        waitText("유효 녹음 일수")
        capture("weekly")
        scrollTo(hasContentDescription("코골이 의심"))
        compose.onNodeWithContentDescription("코골이 의심").performTouchInput { click(Offset(width * 0.55f, centerY)) }
        capture("weekly-selected")
        scrollTo(hasText("선택 해제"))
        capture("weekly-selected-card")
        scrollTo(hasText("시간 비율") and hasClickAction())
        compose.onNode(hasText("시간 비율") and hasClickAction()).performClick()
        compose.onNodeWithText("월간").performClick()
        compose.onNodeWithText("월간").assertIsSelected()
        scrollTo(hasText("녹음 통계"))
        capture("monthly")
        scrollTo(hasContentDescription("코골이 의심"))
        capture("monthly-snoring")
        scrollTo(hasContentDescription("잠꼬대 의심"))
        capture("monthly-speech")
        scrollTo(hasContentDescription("미분류 소음"))
        capture("monthly-noise")
    }

    @Test fun narrowAndLargeFontCanReadAndReachAllCards() {
        show(sample(), narrow = true)
        waitText("유효 녹음 일수")
        capture("large-font")
        scrollTo(hasContentDescription("코골이 의심"))
        capture("large-font-snoring")
        scrollTo(hasContentDescription("미분류 소음"))
        compose.onNodeWithContentDescription("미분류 소음").assertIsDisplayed()
        capture("large-font-noise")
    }

    @Test fun emptyAndExcludedScreens() {
        show(StatisticsRecords(emptyList(), emptyList()))
        waitText("녹음 기록이 없습니다")
        compose.onNodeWithText("수면 녹음 시작하기").assertIsDisplayed()
        capture("empty")
    }

    @Test fun shortRecordScreen() {
        show(StatisticsRecords(listOf(session("short", today, hour / 2)), emptyList()))
        waitText("통계 집계 대상 기록이 없습니다")
        compose.onNodeWithText("제외된 녹음 기록 확인").assertIsDisplayed()
        capture("short")
    }

    private fun show(data: StatisticsRecords, narrow: Boolean = false) {
        compose.setContent {
            val scope = rememberCoroutineScope()
            val model = remember {
                StatisticsViewModel(SavedStateHandle(), { _, _, _ -> flowOf(data) },
                    { today.atTime(12, 0).atZone(zone) }, scope)
            }
            SleepManagerTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(contentAlignment = Alignment.TopCenter) {
                        val density = LocalDensity.current
                        CompositionLocalProvider(LocalDensity provides Density(density.density, if (narrow) 1.8f else 1f)) {
                            StatisticsScreen(model, {}, {}, {}, {}, modifier = if (narrow) Modifier.width(320.dp) else Modifier)
                        }
                    }
                }
            }
        }
    }

    private fun sample(): StatisticsRecords {
        val sessions = listOf(
            session("mon", today.minusDays(3), 8 * hour),
            session("tue", today.minusDays(2), 7 * hour),
            session("short", today.minusDays(1), hour / 2),
            session("thu", today, 6 * hour),
            session("prev", today.minusWeeks(1), 7 * hour),
        )
        val events = sessions.filter { it.id != "short" }.flatMap { session ->
            List(if (session.id == "thu") 28 else 12) {
                StatisticsEvent(session.id, NoiseType.SUSPECTED_SNORING, TimeSpan(it * 120_000L, it * 120_000L + 30_000))
            } + List(4) {
                StatisticsEvent(session.id, NoiseType.SUSPECTED_SLEEP_TALKING, TimeSpan(it * 600_000L + 60_000, it * 600_000L + 65_000))
            } + List(20) {
                StatisticsEvent(session.id, NoiseType.UNCLASSIFIED, TimeSpan(it * 90_000L + 70_000, it * 90_000L + 71_000))
            }
        }
        return StatisticsRecords(sessions, events)
    }

    private fun session(id: String, date: LocalDate, valid: Long) =
        StatisticsSession(id, date.atStartOfDay(zone).toInstant().toEpochMilli(), valid, true, true)

    private fun waitText(value: String) {
        compose.waitUntil(5000) { compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun scrollTo(matcher: SemanticsMatcher) {
        compose.waitUntil(5000) { compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasScrollAction()).performScrollToNode(matcher)
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("reviewScreenshots") != "true") return
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = requireNotNull(context.getExternalFilesDir("statistics-review"))
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
