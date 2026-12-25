package app.yourdreamandroid.domain.session

import org.junit.Assert.*
import org.junit.Test

class RecordingMonitorTest {
    @Test fun retainsOnlyTheMostRecentTwelveSeconds() {
        var monitor = RecordingMonitor()
        repeat(150) { index -> monitor = monitor.append(index * 100L, -index.toDouble()) }
        assertEquals(120, monitor.levels.size)
        assertEquals(-30.0, monitor.levels.first(), 0.0)
        assertEquals(-149.0, monitor.levels.last(), 0.0)
        assertEquals(14_900L, monitor.elapsedMs)
    }
}
