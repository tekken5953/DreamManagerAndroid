package app.sleepmanager.ui.statistics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.*
import app.sleepmanager.ui.session.RecordLoad
import app.sleepmanager.ui.theme.SleepManagerTheme
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class StatisticsGraphInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tapDragCancelAndAccessibilityShareSelection() {
        val first = LocalDate.of(2026, 12, 21)
        val graph = StatisticsGraph(List(7) {
            GraphDay(first.plusDays(it.toLong()), if (it < 6) it.toDouble() else null,
                if (it < 6) GraphDayStatus.VALUE else GraphDayStatus.FUTURE)
        }, GraphUnit.COUNT)
        val committed = mutableStateOf<LocalDate?>(null)
        val preview = mutableStateOf<LocalDate?>(null)
        compose.setContent {
            SleepManagerTheme {
                Column(Modifier.width(280.dp)) {
                    for (title in listOf("graph-one", "graph-two")) {
                        DailyStatisticsGraph(graph, title, Color.Cyan, 64.dp, 40.dp,
                            preview.value ?: committed.value, { preview.value = it }, { committed.value = it })
                    }
                }
            }
        }
        val node = compose.onNodeWithContentDescription("graph-one")
        fun fraction(index: Int) = (40f + (index + 0.5f) * 240f / 7f) / 280f
        node.performTouchInput { click(Offset(width * fraction(1), centerY)) }
        compose.runOnIdle { assertEquals(first.plusDays(1), committed.value) }
        node.performTouchInput { click(Offset(width * fraction(6), centerY)) }
        compose.runOnIdle { assertEquals(first.plusDays(1), committed.value) }
        node.performTouchInput {
            down(Offset(width * fraction(1), centerY))
            moveTo(Offset(width * fraction(4), centerY), delayMillis = 100)
        }
        compose.runOnIdle {
            assertEquals(first.plusDays(4), preview.value)
            assertEquals(first.plusDays(1), committed.value)
        }
        compose.onNodeWithContentDescription("graph-two")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "12.25 (금) · 4건"))
        node.performTouchInput { cancel() }
        compose.runOnIdle {
            assertNull(preview.value)
            assertEquals(first.plusDays(1), committed.value)
        }
        node.performTouchInput {
            swipe(Offset(width * fraction(1), centerY), Offset(width * fraction(3), centerY), 300)
        }
        compose.runOnIdle { assertEquals(first.plusDays(3), committed.value) }
        val actions = compose.onNodeWithContentDescription("graph-two").fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        compose.runOnIdle {
            assertTrue(actions[0].action())
            assertEquals(first.plusDays(2), committed.value)
        }
    }

    @Test fun verticalSwipeScrollsWithoutSelectingDate() {
        val first = LocalDate.of(2026, 12, 21)
        val graph = StatisticsGraph(List(7) { GraphDay(first.plusDays(it.toLong()), 1.0, GraphDayStatus.VALUE) }, GraphUnit.COUNT)
        val selected = mutableStateOf<LocalDate?>(null)
        val scroll = ScrollState(0)
        compose.setContent {
            SleepManagerTheme {
                Column(Modifier.width(280.dp).height(180.dp).verticalScroll(scroll)) {
                    DailyStatisticsGraph(graph, "scroll-graph", Color.Cyan, 112.dp, 40.dp,
                        selected.value, {}, { selected.value = it })
                    Spacer(Modifier.height(400.dp))
                }
            }
        }
        compose.onNodeWithContentDescription("scroll-graph").performTouchInput { swipeUp() }
        compose.runOnIdle {
            assertTrue(scroll.value > 0)
            assertNull(selected.value)
        }
    }

    @Test fun screenSelectionKeepsPeriodTotalsAndScrolledGraphVisible() {
        val today = LocalDate.of(2026, 12, 27)
        val period = StatisticsPeriod.containing(StatisticsPeriodType.WEEK, today)
        val zone = ZoneId.of("Asia/Seoul")
        val session = StatisticsSession("record", today.atStartOfDay(zone).toInstant().toEpochMilli(), 3_600_000, true)
        val events = List(12) { StatisticsEvent(session.id, NoiseType.SUSPECTED_SNORING, TimeSpan(it * 2000L, it * 2000L + 1000)) }
        val result = StatisticsComparison.calculate(period, today, listOf(session), events, zone)
        val state = mutableStateOf(StatisticsUiState(period, today, result = RecordLoad.Loaded(result)))
        compose.setContent {
            SleepManagerTheme {
                StatisticsContent(state.value, {}, {}, {}, {},
                    { state.value = state.value.copy(metric = it) },
                    { state.value = state.value.copy(selectedDate = null) },
                    {}, {}, {}, {}, onSelectDate = { state.value = state.value.copy(selectedDate = it) })
            }
        }
        val list = compose.onNode(hasScrollAction())
        list.performScrollToNode(hasContentDescription("코골이 의심"))
        val graph = compose.onNodeWithContentDescription("코골이 의심")
        graph.performTouchInput { click(Offset(width - 2f, centerY)) }
        compose.runOnIdle {
            assertEquals(today, state.value.selectedDate)
            assertSame(result, state.value.comparison)
        }
        graph.assertIsDisplayed()
        list.performScrollToNode(hasText("시간 비율", substring = false) and hasClickAction())
        compose.onNode(hasText("시간 비율", substring = false) and hasClickAction()).performClick()
        compose.runOnIdle {
            assertEquals(SnoringMetric.DURATION_PERCENT, state.value.metric)
            assertEquals(today, state.value.selectedDate)
            assertEquals(12, state.value.comparison!!.current.snoring!!.count)
        }
        list.performScrollToNode(hasText("선택 해제"))
        compose.onNodeWithText("선택 해제").performClick()
        compose.runOnIdle {
            assertNull(state.value.selectedDate)
            assertSame(result, state.value.comparison)
        }
    }
}
