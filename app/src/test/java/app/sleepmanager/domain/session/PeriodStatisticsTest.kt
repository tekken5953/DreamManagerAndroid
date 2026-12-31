package app.sleepmanager.domain.session

import app.sleepmanager.domain.detection.NoiseType
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PeriodStatisticsTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val monday = LocalDate.parse("2026-12-28")
    private val hour = 3_600_000L
    private val minute = 60_000L
    private val snore = NoiseType.SUSPECTED_SNORING
    private val speech = NoiseType.SUSPECTED_SLEEP_TALKING
    private val noise = NoiseType.UNCLASSIFIED

    @Test fun planExampleWeightsTwoSessionsOnOneDay() {
        val sessions = listOf(session("a", 2), session("b", 6))
        val events = List(8) { event("a", snore, it * 2 * minute, 90_000) } +
            List(12) { event("b", snore, it * minute, 30_000) }
        val result = compare(sessions, events).current
        assertEquals(1, result.validDays)
        assertEquals(8 * hour, result.validMs)
        assertEquals(8.0 * hour, result.averageDailyValidMs!!, 0.0)
        assertEquals(DetectionTotals(20, 18 * minute, 8 * hour), result.snoring)
        assertEquals(2.5, result.snoring!!.hourlyCount, 0.0)
        assertEquals(3.75, result.snoring.durationPercent, 0.0)
        assertEquals(result.snoring, result.days.first().snoring)
    }

    @Test fun duplicateAndOverlappingOffsetsAreLocalToSessionAndType() {
        val sessions = listOf(session("a"), session("b"))
        val events = listOf(
            event("a", snore, 500, 1000), event("a", snore), event("a", snore),
            event("a", speech), event("a", speech), event("a", speech, 500),
            event("a", noise), event("a", noise), event("b", noise),
            event("b", snore), event("b", noise, -1), event("b", snore, 0, 0),
            event("b", snore, hour), event("b", noise, hour),
        )
        val result = compare(sessions, events).current
        assertEquals(DetectionTotals(3, 2500, 2 * hour), result.snoring)
        assertEquals(DetectionTotals(2, 1500, hour), result.sleepTalking)
        assertEquals(2, result.unclassifiedCount)
    }

    @Test fun missingElapsedRestoresGapUnionWithoutReducingValidTime() {
        val gaps = listOf(TimeSpan(500, 1500), TimeSpan(0, 1000))
        val session = session("a").copy(gaps = gaps)
        val events = listOf(event("a", snore, hour), event("a", snore, hour + 1500))
        val result = compare(listOf(session), events).current
        assertEquals(DetectionTotals(1, 1000, hour), result.snoring)
        val saved = compare(listOf(session.copy(elapsedMs = hour)), events).current
        assertEquals(DetectionTotals(0, 0, hour), saved.snoring)
    }

    @Test fun speechCoverageIncludesEnabledZeroAndLegacyEventsOnly() {
        val sessions = listOf(
            session("unknown", 4), session("enabled", speechEnabled = true),
            session("legacy", 2, monday.plusDays(1)),
            session("disabled", date = monday.plusDays(2), speechEnabled = false),
        )
        val result = compare(sessions, listOf(event("legacy", speech))).current
        assertEquals(3, result.validDays)
        assertEquals(8 * hour, result.validMs)
        assertEquals(8.0 * hour / 3, result.averageDailyValidMs!!, 0.0)
        assertEquals(2, result.speechDays)
        assertEquals(DetectionTotals(0, 0, hour), result.days[0].sleepTalking)
        assertNull(result.days[2].sleepTalking)
        assertEquals(DetectionTotals(1, 1000, 3 * hour), result.sleepTalking)
        assertEquals(1.0 / 3, result.sleepTalking!!.hourlyCount, 1e-12)
    }

    @Test fun changesUseWeightedTotalsAndSameWeekdaysIncludingZero() {
        val sessions = listOf(
            session("previous", 2, monday.minusWeeks(1), true), session("later", date = monday.minusDays(3)),
            session("now", speechEnabled = true), session("zero", 3, monday.plusDays(1)),
        )
        val events = listOf(
            event("previous", snore, duration = 6 * minute), event("previous", noise),
            event("later", snore), event("now", snore, duration = 6 * minute),
            event("now", snore, 10 * minute, 6 * minute), event("now", speech, duration = 9 * minute),
        )
        val result = compare(sessions, events)
        assertEquals(4, result.previous.days.size)
        assertEquals(2 * hour, result.previous.validMs)
        assertEquals(4 * hour, result.current.validMs)
        assertEquals(DetectionChange(1, 0.0, 0.0), result.snoringChange)
        assertEquals(DetectionChange(1, 1.0, 15.0), result.sleepTalkingChange)
        assertEquals(-1, result.unclassifiedChange)
        assertEquals(0, result.current.days[1].snoring!!.count)
    }

    @Test fun januaryComparesOnlyElapsedDatesInDecemberAndKeepsNegativeChanges() {
        val today = LocalDate.parse("2027-01-02")
        val sessions = listOf(
            session("dec2", 2, date = LocalDate.parse("2026-12-02")),
            session("dec3", date = LocalDate.parse("2026-12-03")),
            session("jan1", date = today.minusDays(1)), session("jan2", 3, date = today),
        )
        val events = listOf(
            event("dec2", snore, duration = 6 * minute),
            event("dec2", snore, 10 * minute, 6 * minute),
            event("dec3", snore), event("jan1", snore, duration = 6 * minute),
        )
        val result = StatisticsComparison.calculate(
            StatisticsPeriod.containing(StatisticsPeriodType.MONTH, today), today, sessions, events, zone,
        )
        assertEquals(31, result.current.days.size)
        assertEquals(LocalDate.parse("2026-12-02"), result.previous.days.last().day.date)
        assertEquals(DetectionChange(-1, -0.75, -7.5), result.snoringChange)
    }

    @Test fun noEligibleRecordingSuppressesComparisonAndPreservesExclusions() {
        val sessions = listOf(
            session("short").copy(validMs = hour - 1), session("error").copy(completed = false),
            session("previous", date = monday.minusWeeks(1), speechEnabled = true),
        )
        val result = compare(sessions, sessions.map { event(it.id, snore) })
        assertEquals(1, result.current.shortCompletedCount)
        assertEquals(0, result.current.validDays)
        assertNull(result.current.averageDailyValidMs)
        assertNull(result.current.snoring)
        assertNull(result.current.unclassifiedCount)
        assertNull(result.snoringChange)
        assertNull(result.sleepTalkingChange)
        assertNull(result.unclassifiedChange)
        val noPrevious = compare(listOf(session("zero")), emptyList())
        assertEquals(0, noPrevious.current.snoring!!.count)
        assertNull(noPrevious.snoringChange)
    }

    @Test fun missingSpeechHistorySuppressesOnlySpeechChange() {
        val sessions = listOf(session("legacy", date = monday.minusWeeks(1)), session("now", speechEnabled = true))
        val result = compare(sessions, emptyList())
        assertNull(result.sleepTalkingChange)
        assertEquals(DetectionChange(0, 0.0, 0.0), result.snoringChange)
        assertEquals(0, result.unclassifiedChange)
    }

    private fun compare(sessions: List<StatisticsSession>, events: List<StatisticsEvent>) =
        StatisticsComparison.calculate(
            StatisticsPeriod.containing(StatisticsPeriodType.WEEK, monday),
            monday.plusDays(3), sessions, events, zone,
        )

    private fun session(
        id: String,
        hours: Int = 1,
        date: LocalDate = monday,
        speechEnabled: Boolean? = null,
    ) = StatisticsSession(
        id, date.atStartOfDay(zone).toInstant().toEpochMilli(),
        hours * hour, completed = true, speechAnalysisEnabled = speechEnabled,
    )

    private fun event(id: String, type: NoiseType, start: Long = 0, duration: Long = 1000) =
        StatisticsEvent(id, type, TimeSpan(start, start + duration))
}
