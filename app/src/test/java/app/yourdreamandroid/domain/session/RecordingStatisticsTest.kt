package app.yourdreamandroid.domain.session

import org.junit.Assert.*
import org.junit.Test

class RecordingStatisticsTest {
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
}
