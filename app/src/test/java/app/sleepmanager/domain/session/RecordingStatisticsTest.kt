package app.sleepmanager.domain.session

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class RecordingStatisticsTest {
    private val start = ZonedDateTime.parse("2026-12-29T23:30:00+09:00[Asia/Seoul]")
    private val hour = 3_600_000L

    @Test fun midnightUsesEventStartsAndCountsDuplicatesOnce() {
        val midnight = hour / 2
        val crossing = TimeSpan(midnight - 100, midnight + 100)
        val stats = RecordingStatistics.calculate(
            validMs = hour,
            snoring = listOf(TimeSpan(midnight, midnight + 500), crossing, crossing,
                TimeSpan(0, 100), TimeSpan(hour, hour + 100), TimeSpan(500, 500)),
            gaps = emptyList(),
            window = RecordingWindow(start.toInstant().toEpochMilli(), hour, start.zone),
        )
        val rows = stats.snoringByHour
        assertEquals(listOf(2, 1), rows.map { it.count })
        assertEquals(stats.snoringCount, rows.sumOf { it.count })
        assertEquals(start, rows.first().start)
        assertEquals(start.plusMinutes(30), rows.last().start)
        assertEquals(start.plusHours(1), rows.last().endExclusive)
    }

    @Test fun overlappingGapsAreClippedAndMergedWithinEachHour() {
        val midnight = hour / 2
        val stats = RecordingStatistics.calculate(
            validMs = hour - 300,
            snoring = emptyList(),
            gaps = listOf(TimeSpan(midnight + 500, midnight + hour + 200),
                TimeSpan(midnight - 100, midnight + 1000)),
            window = RecordingWindow(start.toInstant().toEpochMilli(), 2 * hour, start.zone),
        )
        val rows = stats.snoringByHour
        assertEquals(listOf(100L, hour, 200L), rows.map { it.missingMs })
        assertEquals(rows.sumOf { it.missingMs }, stats.gapMs)
        assertEquals(listOf(false, true, false), rows.map { it.fullyMissing })
        assertTrue(rows.all { it.count == 0 })
    }

    @Test fun partialRecordingEndingOnTheHourHasNoExtraRow() {
        val window = RecordingWindow(start.toInstant().toEpochMilli(), hour / 2, start.zone)
        val stats = RecordingStatistics.calculate(hour / 2, listOf(TimeSpan(0, 100)), emptyList(), window = window)
        assertNull(stats.hourlyCount)
        assertEquals(1, stats.snoringByHour.single().count)
        assertEquals(start.plusMinutes(30), stats.snoringByHour.single().endExclusive)
        assertTrue(RecordingStatistics.calculate(0, emptyList(), emptyList(), window = window).snoringByHour.isEmpty())
    }

    @Test fun missingElapsedTimeIncludesGapsBeforeTheLastEvent() {
        val stats = RecordingStatistics.calculate(
            validMs = hour / 2,
            snoring = listOf(TimeSpan(hour / 2, hour / 2 + 100)),
            gaps = listOf(TimeSpan(0, 1000), TimeSpan(500, 1000)),
            window = RecordingWindow(start.toInstant().toEpochMilli(), 0, start.zone),
        )
        assertEquals(listOf(0, 1), stats.snoringByHour.map { it.count })
        assertEquals(start.plusMinutes(30).plusSeconds(1), stats.snoringByHour.last().endExclusive)
    }

    @Test fun repeatedClockHourKeepsBothOffsets() {
        val local = ZonedDateTime.parse("2026-11-01T01:00:00-04:00[America/New_York]")
        val stats = RecordingStatistics.calculate(
            validMs = 2 * hour,
            snoring = listOf(TimeSpan(hour, hour + 100)),
            gaps = emptyList(),
            window = RecordingWindow(local.toInstant().toEpochMilli(), 2 * hour, local.zone),
        )
        assertEquals(listOf(local, local.plusHours(1)), stats.snoringByHour.map { it.start })
        assertEquals(listOf(0, 1), stats.snoringByHour.map { it.count })
    }

    @Test fun bothDetectionsUseTheSameRecordingBoundaries() {
        val events = listOf(TimeSpan(-300, 50), TimeSpan(1000, 1200))
        val stats = RecordingStatistics.calculate(1000, events, emptyList(), events,
            RecordingWindow(start.toInstant().toEpochMilli(), 1000, start.zone))
        assertNull(stats.firstSpeechOffsetMs)
        assertNull(stats.firstSnoringOffsetMs)
        assertEquals(0, stats.sleepTalking?.count)
        assertEquals(0, stats.snoringByHour.single().count)
    }

    @Test fun zeroTimeAndEmptyIntervals() {
        val empty = RecordingStatistics.calculate(0, emptyList(), emptyList())
        assertEquals(0, empty.snoringCount)
        assertEquals(0L, empty.snoringMs)
        assertNull(empty.hourlyCount)
        assertNull(empty.averageIntervalMs)
        val single = RecordingStatistics.calculate(60_000, listOf(TimeSpan(1000, 2000)), emptyList())
        assertNull(single.hourlyCount)
        assertNull(single.averageIntervalMs)
    }

    @Test fun unionDurationAndGapFreeIntervals() {
        val a = TimeSpan(1000, 3000)
        val stats = RecordingStatistics.calculate(3_600_000, listOf(
            TimeSpan(9000, 10_000), a, TimeSpan(2000, 4000), a, TimeSpan(12_000, 13_000),
        ), listOf(TimeSpan(5000, 6000)))
        assertEquals(4, stats.snoringCount)
        assertEquals(5000L, stats.snoringMs)
        assertEquals(4.0, stats.hourlyCount!!, 0.001)
        assertEquals(2, stats.intervalCount)
        assertEquals(2000.0, stats.averageIntervalMs!!, 0.001)
    }

    @Test fun hourlyCountRequiresAnHourOfValidRecording() {
        val events = listOf(TimeSpan(1000, 2000), TimeSpan(3000, 4000))
        assertNull(RecordingStatistics.calculate(3_599_999, events, emptyList()).hourlyCount)
        assertEquals(2.0, RecordingStatistics.calculate(3_600_000, events, emptyList()).hourlyCount!!, 0.001)
        assertEquals(1.0, RecordingStatistics.calculate(7_200_000, events, emptyList()).hourlyCount!!, 0.001)
    }

    @Test fun allIntervalsCrossGaps() {
        val stats = RecordingStatistics.calculate(10000, listOf(TimeSpan(0, 100), TimeSpan(500, 600)),
            listOf(TimeSpan(100, 400)))
        assertEquals(0, stats.intervalCount)
        assertNull(stats.averageIntervalMs)
    }

    @Test fun bothTypesCalculateDurationAndIntervalsFromValidEvents() {
        val first = TimeSpan(0, 2000)
        val events = listOf(first, first, TimeSpan(1000, 4000), TimeSpan(8000, 9000))
        val stats = RecordingStatistics.calculate(10000, events, listOf(TimeSpan(5000, 6000)), events)
        val expected = EventStatistics(3, 5000, null, 50.0, 2000.0, 3000, 1000.0, 1)
        assertEquals(expected, stats.snoring)
        assertEquals(expected, stats.sleepTalking)
    }

    @Test fun emptyDetectionAndUnavailableRecordingHaveDistinctRatios() {
        val empty = RecordingStatistics.calculate(10000, emptyList(), emptyList(), emptyList())
        assertEquals(0.0, empty.snoring.durationPercent!!, 0.001)
        assertEquals(empty.snoring, empty.sleepTalking)
        assertNull(empty.snoring.averageDurationMs)
        assertNull(empty.snoring.longestDurationMs)
        val unavailable = RecordingStatistics.calculate(0, emptyList(), emptyList())
        assertNull(unavailable.snoring.durationPercent)
        assertNull(unavailable.sleepTalking)
    }
}
