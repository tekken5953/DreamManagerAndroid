package app.sleepmanager.domain.session

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatisticsPeriodTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private val hour = 3_600_000L

    @Test fun weekAcrossYearAndCurrentComparison() {
        val today = LocalDate.parse("2026-12-31")
        val week = StatisticsPeriod.containing(StatisticsPeriodType.WEEK, today)
        assertEquals(range("2026-12-28", "2027-01-04"), week.range)
        assertEquals(range("2026-12-21", "2026-12-25"), week.comparisonRange(today))
        assertEquals(range("2026-12-21", "2026-12-28"), week.comparisonRange(today.plusWeeks(1)))
        assertNull(week.next(today))
        assertEquals(week, week.previous().next(today))
    }

    @Test fun monthUsesCalendarAndClampsPreviousComparison() {
        val today = LocalDate.parse("2024-03-31")
        val march = StatisticsPeriod.containing(StatisticsPeriodType.MONTH, today)
        assertEquals(range("2024-03-01", "2024-04-01"), march.range)
        assertEquals(range("2024-02-01", "2024-03-01"), march.comparisonRange(today))
        assertEquals(range("2024-02-01", "2024-02-16"), march.comparisonRange(today.withDayOfMonth(15)))
        assertEquals(29, march.previous().range.dates().size)
        val january = StatisticsPeriod.containing(StatisticsPeriodType.MONTH, LocalDate.parse("2025-01-01"))
        assertEquals(range("2024-12-01", "2025-01-01"), january.comparisonRange(today.plusYears(1)))
        assertEquals(28, StatisticsPeriod.containing(StatisticsPeriodType.MONTH, LocalDate.parse("2025-02-01")).range.dates().size)
    }

    @Test fun queryUsesLocalMidnightAndDaylightSaving() {
        val zone = ZoneId.of("America/New_York")
        val dates = range("2026-03-08", "2026-03-09")
        val epoch = dates.epochRange(zone)
        assertEquals(23 * hour, epoch.endMs - epoch.startMs)
    }

    @Test fun selectionUsesHalfOpenLocalDateRangeAndRetainsMixedExclusions() {
        val dates = range("2027-01-01", "2027-01-02")
        val epoch = dates.epochRange(seoul)
        val records = listOf(
            StatisticsSession("before", epoch.startMs - 1, hour, true),
            StatisticsSession("start", epoch.startMs, hour - 1, true),
            StatisticsSession("other", epoch.endMs - 1, hour, false),
            StatisticsSession("end", epoch.endMs, hour, true),
        )
        val day = StatisticsSessionSelection.select(dates, records, dates.start, seoul).single()
        assertEquals(StatisticsDayStatus.OTHER_EXCLUDED, day.status)
        assertEquals(listOf("start"), day.shortCompleted.map { it.id })
        assertEquals(listOf("other"), day.otherExcluded.map { it.id })
        assertTrue(day.included.isEmpty())
    }

    @Test fun selectionUsesIndividualValidTimeAndStartDate() {
        val today = LocalDate.parse("2026-12-31")
        val dates = range("2026-12-28", "2027-01-04")
        val records = listOf(
            session("outside", "2026-12-27", 8 * hour),
            session("short1", "2026-12-28", 40 * 60_000L),
            session("short2", "2026-12-28", 40 * 60_000L),
            session("recording", "2026-12-29", 8 * hour, false),
            session("interrupted", "2026-12-29", hour, false),
            session("error", "2026-12-29", 100L, false),
            session("below", "2026-12-31", hour - 100),
            session("exact", "2026-12-31", hour),
            session("overnight", "2026-12-31", 7 * hour),
            session("future", "2027-01-01", hour),
            session("end", "2027-01-04", hour),
        )
        val days = StatisticsSessionSelection.select(dates, records, today, seoul)
        assertEquals(7, days.size)
        assertEquals(StatisticsDayStatus.SHORT_ONLY, days[0].status)
        assertEquals(2, days[0].shortCompleted.size)
        assertEquals(StatisticsDayStatus.OTHER_EXCLUDED, days[1].status)
        assertEquals(3, days[1].otherExcluded.size)
        assertEquals(StatisticsDayStatus.NO_RECORDING, days[2].status)
        assertEquals(StatisticsDayStatus.INCLUDED, days[3].status)
        assertEquals(listOf("exact", "overnight"), days[3].included.map { it.id })
        assertEquals(8 * hour, days[3].included.sumOf { it.validMs })
        assertEquals(listOf("below"), days[3].shortCompleted.map { it.id })
        assertTrue(days.drop(4).all { it.status == StatisticsDayStatus.FUTURE && it.included.isEmpty() })
        assertEquals(listOf("exact", "overnight"), StatisticsSessionSelection.select(
            range("2026-12-01", "2027-01-01"), records, today, seoul,
        ).last().included.map { it.id })
    }

    private fun range(start: String, end: String) =
        StatisticsDateRange(LocalDate.parse(start), LocalDate.parse(end))

    private fun session(id: String, date: String, validMs: Long, completed: Boolean = true) =
        StatisticsSession(id, LocalDate.parse(date).atTime(23, 0).atZone(seoul).toInstant().toEpochMilli(), validMs, completed)
}
