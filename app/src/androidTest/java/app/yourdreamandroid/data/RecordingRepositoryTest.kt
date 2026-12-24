package app.yourdreamandroid.data

import androidx.room.Room
import androidx.room.RoomDatabase
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteException
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RecordingRepositoryTest {
    @Test fun fullDatabaseRejectsEventAndPreservesCheckpoint() = runBlocking(Dispatchers.IO) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-full-${UUID.randomUUID()}.db"
        val database = Room.databaseBuilder(context, RecordingDatabase::class.java, name)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE).build()
        try {
            val repository = RecordingRepository(database, "test-process")
            repository.start(RecordingSession("test", "", 1000, p90Dbfs = -40.0, inputRoute = "mic"))
            repository.checkpoint("test", 10_000, 9_000)
            val sqlite = database.openHelper.writableDatabase
            val pages = sqlite.query("PRAGMA page_count").use { it.moveToFirst(); it.getInt(0) }
            sqlite.query("PRAGMA max_page_count = $pages").use {
                assertTrue(it.moveToFirst())
                assertEquals(pages, it.getInt(0))
            }
            try {
                repository.save(RecordingEvent("test", 100, 200, "UNCLASSIFIED", -30.0,
                    "x".repeat(128 * 1024), null), 11_000, 10_000)
                fail("SQLiteFullException expected")
            } catch (failure: SQLiteException) {
                // SQLITE_FULL은 트랜잭션을 자동 롤백할 수 있어 Room의 종료 단계 오류가 전달될 수 있다.
                assertTrue(failure is SQLiteFullException ||
                    failure.message?.contains("cannot rollback - no transaction is active") == true)
                assertTrue(repository.events("test").first().isEmpty())
                assertEquals(9_000L, repository.sessions().first().single().validMs)
            } finally {
                sqlite.query("PRAGMA max_page_count = 2147483646").use { it.moveToFirst() }
            }
            repository.finish("test", 10_000, 9_000, 11_000, false)
            assertEquals("ERROR", repository.sessions().first().single().status)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test fun persistenceRecoveryAndCascadeDeletion() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-recordings-${UUID.randomUUID()}.db"
        fun open() = Room.databaseBuilder(context, RecordingDatabase::class.java, name).build()
        var database = open()
        try {
            val repository = RecordingRepository(database, "first-process")
            repository.start(RecordingSession("finished", "", 1000, p90Dbfs = -40.0, inputRoute = "mic"))
            val event = RecordingEvent("finished", 200, 800, "SUSPECTED_SNORING", -20.0, "yamnet", 0.9f)
            repository.save(event, 1000, 900)
            repository.save(event, 1000, 900)
            repository.checkpoint("finished", 1200, 1000, RecordingGap("finished", 800, 900))
            assertEquals(0, repository.delete("finished"))
            repository.finish("finished", 1500, 1300, 2500, true)
            repository.finish("finished", 9000, 9000, 10000, false)
            repository.start(RecordingSession("interrupted", "", 3000, p90Dbfs = -45.0, inputRoute = "mic"))
            repository.checkpoint("interrupted", 10000, 9800)
            repository.recover()
            assertEquals("RECORDING", repository.sessions().first().first { it.id == "interrupted" }.status)
            database.close()

            database = open()
            val reopened = RecordingRepository(database, "second-process")
            val sessions = reopened.sessions().first().associateBy { it.id }
            val finished = requireNotNull(sessions["finished"])
            assertEquals("COMPLETED", finished.status)
            assertEquals(1300L, finished.validMs)
            assertEquals(2500L, finished.endedAtMs)
            val interrupted = requireNotNull(sessions["interrupted"])
            assertEquals("INTERRUPTED", interrupted.status)
            assertEquals(13000L, interrupted.endedAtMs)
            assertEquals(9800L, interrupted.validMs)
            assertEquals(listOf(event), reopened.events("finished").first())
            assertEquals(listOf(RecordingGap("finished", 800, 900)), reopened.gaps("finished").first())
            val detail = requireNotNull(reopened.detail("finished").first())
            assertEquals(finished, detail.session)
            assertEquals(listOf(event), detail.events)
            assertEquals(listOf(RecordingGap("finished", 800, 900)), detail.gaps)
            assertEquals(1, reopened.delete("finished"))
            assertTrue(reopened.events("finished").first().isEmpty())
            assertTrue(reopened.gaps("finished").first().isEmpty())
            assertNull(reopened.detail("finished").first())
            assertEquals(listOf("interrupted"), reopened.sessions().first().map { it.id })
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
