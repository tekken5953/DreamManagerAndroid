package app.sleepmanager.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.sleepmanager.domain.session.StatisticsComparison
import app.sleepmanager.domain.session.StatisticsPeriod
import app.sleepmanager.domain.session.StatisticsPeriodType
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class StatisticsRepositoryTest {
    @Test fun observesBothRangesAndCascadingDeletion() = runBlocking(Dispatchers.IO) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, RecordingDatabase::class.java).build()
        val zone = ZoneId.of("Asia/Seoul")
        val today = LocalDate.parse("2027-01-02")
        val period = StatisticsPeriod.containing(StatisticsPeriodType.MONTH, today)
        val current = period.range.epochRange(zone)
        val previous = period.comparisonRange(today).epochRange(zone)
        val dao = db.recordings()
        val repository = RecordingRepository(db)
        suspend fun insert(id: String, start: Long) {
            dao.insertSession(RecordingSession(id, "p", start, validMs = 3_600_000,
                p90Dbfs = -40.0, inputRoute = "mic", status = RecordingStatus.COMPLETED))
        }
        try {
            val snapshots = Channel<StatisticsRecords>(Channel.UNLIMITED)
            val collector = launch { repository.statisticsRecords(period, today, zone).collect { snapshots.send(it) } }
            try {
                assertTrue(withTimeout(5000) { snapshots.receive() }.sessions.isEmpty())
            } finally {
                collector.cancelAndJoin()
            }
            insert("before", previous.startMs - 1)
            insert("legacy", previous.startMs)
            insert("previousEnd", previous.endMs)
            insert("empty", current.startMs)
            insert("event", current.startMs + 1)
            insert("currentEnd", current.endMs)
            dao.insertEvent(RecordingEvent("legacy", 0, 500, "SUSPECTED_SLEEP_TALKING", -20.0, null, null))
            dao.insertEvent(RecordingEvent("event", 0, 500, "SUSPECTED_SNORING", -20.0, null, null))
            dao.insertGap(RecordingGap("event", 1000, 1500))
            val updates = Channel<StatisticsRecords>(Channel.UNLIMITED)
            val observer = launch { repository.statisticsRecords(period, today, zone).collect { updates.send(it) } }
            try {
                val first = withTimeout(5000) { updates.receive() }
                assertEquals(setOf("legacy", "empty", "event"), first.sessions.map { it.id }.toSet())
                assertEquals(2, first.events.size)
                assertNull(first.sessions.first { it.id == "legacy" }.speechAnalysisEnabled)
                assertEquals(1, first.sessions.first { it.id == "event" }.gaps.size)
                val comparison = StatisticsComparison.calculate(period, today, first.sessions, first.events, zone)
                assertEquals(2 * 3_600_000L, comparison.current.validMs)
                assertEquals(1, comparison.previous.sleepTalking?.count)
                assertEquals(1, repository.delete("event"))
                val after = withTimeout(5000) { updates.receive() }
                assertEquals(setOf("legacy", "empty"), after.sessions.map { it.id }.toSet())
                assertEquals(listOf("legacy"), after.events.map { it.sessionId })
                val updated = StatisticsComparison.calculate(period, today, after.sessions, after.events, zone)
                assertEquals(0, updated.current.snoring?.count)
            } finally {
                observer.cancelAndJoin()
            }
        } finally {
            db.close()
        }
        Unit
    }
}
