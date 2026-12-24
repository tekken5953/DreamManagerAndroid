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
        assertEquals(60.0, single.hourlyCount!!, 0.001)
        assertNull(single.averageIntervalMs)
    }

    @Test fun unionDurationAndGapFreeIntervals() {
        val a = TimeSpan(1000, 3000)
        val stats = RecordingStatistics.calculate(360_000, listOf(
            TimeSpan(9000, 10_000), a, TimeSpan(2000, 4000), a, TimeSpan(12_000, 13_000),
        ), listOf(TimeSpan(5000, 6000)))
        assertEquals(4, stats.snoringCount)
        assertEquals(5000L, stats.snoringMs)
        assertEquals(40.0, stats.hourlyCount!!, 0.001)
        assertEquals(2, stats.intervalCount)
        assertEquals(2000.0, stats.averageIntervalMs!!, 0.001)
    }

    @Test fun allIntervalsCrossGaps() {
        val stats = RecordingStatistics.calculate(10000, listOf(TimeSpan(0, 100), TimeSpan(500, 600)),
            listOf(TimeSpan(100, 400)))
        assertEquals(0, stats.intervalCount)
        assertNull(stats.averageIntervalMs)
    }
}
