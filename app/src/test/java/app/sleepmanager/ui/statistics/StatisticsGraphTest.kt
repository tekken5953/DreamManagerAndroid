package app.sleepmanager.ui.statistics

import app.sleepmanager.domain.session.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatisticsGraphTest {
    private val date = LocalDate.of(2026, 12, 1)
    private val zone = ZoneId.of("Asia/Seoul")

    @Test fun allDateCountsUseSameCentersAndBoundaries() {
        for (size in listOf(7, 28, 29, 30, 31)) {
            val graph = StatisticsGraph(List(size) { GraphDay(date.plusDays(it.toLong()), 0.0, GraphDayStatus.VALUE) }, GraphUnit.COUNT)
            val width = 310f
            for (index in 0 until size) {
                assertEquals(graph.days[index].date, graph.dateAt((index + 0.5f) * width / size, width))
            }
            assertEquals(date, graph.dateAt(-10f, width))
            assertEquals(graph.days.last().date, graph.dateAt(width, width))
            assertNull(graph.dateAt(0f, 0f))
        }
    }

    @Test fun futureCannotBeSelectedByTouchOrAccessibility() {
        val graph = StatisticsGraph(List(7) {
            GraphDay(date.plusDays(it.toLong()), null, if (it < 3) GraphDayStatus.MISSING else GraphDayStatus.FUTURE)
        }, GraphUnit.COUNT)
        assertNull(graph.dateAt(35f, 70f))
        assertEquals(date.plusDays(2), graph.moveDate(null, 1))
        assertEquals(date.plusDays(1), graph.moveDate(date.plusDays(2), -1))
        assertNull(graph.moveDate(date.plusDays(2), 1))
        assertNull(graph.moveDate(date, -1))
    }

    @Test fun ticksIncludeMaximumAndZeroAndThinCrowdedLabels() {
        assertEquals(0.0, graphMaximum(0.0, GraphUnit.COUNT), 0.0)
        assertEquals(20.0, graphMaximum(12.0, GraphUnit.COUNT), 0.0)
        assertEquals(0.5, graphMaximum(0.31, GraphUnit.PERCENT), 1e-9)
        assertEquals(listOf(0, 4, 9, 14, 19, 24, 30), graphLabelIndices(31, true, 10f, 20f))
        val narrow = graphLabelIndices(28, true, 4f, 30f)
        assertEquals(0, narrow.first())
        assertEquals(27, narrow.last())
        assertTrue(narrow.zipWithNext().all { (a, b) -> (b - a) * 4f >= 30f })
    }

    @Test fun allTypesShareDatesButDistinguishZeroMissingShortAndUnknown() {
        val period = StatisticsPeriod.containing(StatisticsPeriodType.MONTH, date)
        val oneHour = 3_600_000L
        fun session(id: String, offset: Long, valid: Long, completed: Boolean = true) =
            StatisticsSession(id, date.plusDays(offset).atStartOfDay(zone).toInstant().toEpochMilli(), valid, completed)
        val sessions = listOf(session("valid", 0, oneHour), session("short", 1, oneHour - 1),
            session("failed", 2, oneHour, false))
        val comparison = StatisticsComparison.calculate(period, date.plusDays(3), sessions, emptyList(), zone)
        val days = comparison.current.days
        val snore = snoringGraph(days, SnoringMetric.COUNT)
        val speech = dailyGraph(days, GraphUnit.COUNT) { it.sleepTalking?.count?.toDouble() }
        assertEquals(listOf(GraphDayStatus.VALUE, GraphDayStatus.SHORT, GraphDayStatus.EXCLUDED, GraphDayStatus.MISSING, GraphDayStatus.FUTURE),
            snore.days.take(5).map { it.status })
        assertEquals(0.0, snore.days.first().value)
        assertEquals(GraphDayStatus.UNKNOWN, speech.days.first().status)
        assertNull(speech.days.first().value)
        assertEquals(snore.days.map { it.date }, speech.days.map { it.date })
        val ratio = snoringGraph(days, SnoringMetric.DURATION_PERCENT)
        val hourly = snoringGraph(days, SnoringMetric.HOURLY_COUNT)
        assertFalse(snore.line)
        assertTrue(ratio.line)
        assertTrue(hourly.line)
        assertEquals(snore.days.map { it.status }, ratio.days.map { it.status })
        assertEquals(snore.days.map { it.date }, hourly.days.map { it.date })
    }
}
