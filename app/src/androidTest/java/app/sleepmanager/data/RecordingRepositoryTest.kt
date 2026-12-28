package app.sleepmanager.data

import androidx.room.Room
import androidx.room.RoomDatabase
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteException
import androidx.test.platform.app.InstrumentationRegistry
import app.sleepmanager.domain.session.PlaybackStatus
import app.sleepmanager.audio.encodeClip
import java.io.File
import app.sleepmanager.ui.session.result
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RecordingRepositoryTest {
    @Test fun clipReplacementRecoveryAndDeletion() = runBlocking(Dispatchers.IO) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.noBackupFilesDir, "test-clips-${UUID.randomUUID()}")
        val db = Room.inMemoryDatabaseBuilder(context, RecordingDatabase::class.java).build()
        val storage = ClipStorage(db, directory)
        val repository = RecordingRepository(db, clipStorage = storage)
        try {
            repository.start(RecordingSession("test", "", System.currentTimeMillis(),
                p90Dbfs = -40.0, inputRoute = "mic", clipsEnabled = true))
            val event = RecordingEvent("test", 0, 500, "SUSPECTED_SNORING", -20.0, "yamnet", 0.8f)
            repository.save(event, 1000, 1000)
            storage.store("test", 0, 500, 0, 1000, null, null) { encodeClip(ShortArray(16_000), it) }
            val original = db.recordings().clips("test").single()
            val file = File(directory, original.fileName)
            assertTrue(file.length() > 0)
            // 외래 키 위반으로 교체가 롤백되면 기존 파일과 연결이 남아야 한다.
            val failed = runCatching {
                storage.store("test", 1000, 1500, 1000, 2000, 0, 500) { file.copyTo(it) }
            }
            assertTrue(failed.isFailure)
            assertEquals(original, db.recordings().clips("test").single())
            assertTrue(file.exists())
            repository.save(event.copy(startMs = 1000, endMs = 1500), 2000, 2000)
            storage.store("test", 1000, 1500, 1000, 2000, 0, 500) { file.copyTo(it) }
            assertFalse(file.exists())
            val replacement = File(directory, db.recordings().clips("test").single().fileName)
            repository.save(event.copy(startMs = 2000, endMs = 2500), 3000, 3000)
            storage.store("test", 2000, 2500, 2000, 3000, null, null) { replacement.copyTo(it) }
            repository.save(event.copy(startMs = 3000, endMs = 3500, type = "SUSPECTED_SLEEP_TALKING"), 4000, 4000)
            storage.store("test", 3000, 3500, 3000, 4000, null, null) { replacement.copyTo(it) }
            File(directory, "orphan.tmp").writeText("test")
            repository.finish("test", 4000, 4000, System.currentTimeMillis(), true)
            val detail = requireNotNull(repository.detail("test").first())
            assertEquals(4, detail.events.size)
            val clips = detail.clips.sortedBy { it.startMs }
            assertEquals(listOf(1, 2, 1), clips.map { it.number })
            assertEquals(clips.map { it.fileName }.toSet(), directory.list()!!.toSet())
            storage.deleteClip("test", clips.first().fileName)
            val remaining = requireNotNull(repository.detail("test").first()).clips.sortedBy { it.startMs }
            assertEquals(listOf(2, 1), remaining.map { it.number })
            assertEquals(1, repository.delete("test"))
            assertTrue(directory.list()!!.isEmpty())
        } finally {
            db.close()
            directory.listFiles()?.forEach { it.delete() }
            directory.delete()
        }
        Unit
    }

    @Test fun migrationKeepsLegacyEventsAndUnknownPlayback() = runBlocking(Dispatchers.IO) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-v1-${UUID.randomUUID()}.db"
        try {
            context.openOrCreateDatabase(name, 0, null).use { db ->
                db.execSQL("CREATE TABLE IF NOT EXISTS sessions (id TEXT NOT NULL, processId TEXT NOT NULL, startedAtMs INTEGER NOT NULL, endedAtMs INTEGER, elapsedMs INTEGER NOT NULL, validMs INTEGER NOT NULL, p90Dbfs REAL NOT NULL, inputRoute TEXT NOT NULL, status TEXT NOT NULL, PRIMARY KEY(id))")
                db.execSQL("CREATE TABLE IF NOT EXISTS events (sessionId TEXT NOT NULL, startMs INTEGER NOT NULL, endMs INTEGER NOT NULL, type TEXT NOT NULL, peakDbfs REAL NOT NULL, modelVersion TEXT, score REAL, PRIMARY KEY(sessionId, startMs, endMs), FOREIGN KEY(sessionId) REFERENCES sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE TABLE IF NOT EXISTS gaps (sessionId TEXT NOT NULL, startMs INTEGER NOT NULL, endMs INTEGER NOT NULL, PRIMARY KEY(sessionId, startMs), FOREIGN KEY(sessionId) REFERENCES sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("INSERT INTO sessions VALUES ('old','p',1000,3000,2000,1800,-40,'mic','COMPLETED')")
                db.execSQL("INSERT INTO events VALUES ('old',100,500,'SUSPECTED_SNORING',-20,'yamnet',0.9)")
                db.execSQL("INSERT INTO gaps VALUES ('old',600,800)")
                db.version = 1
            }
            val database = Room.databaseBuilder(context, RecordingDatabase::class.java, name)
                .addMigrations(RecordingDatabase.MIGRATION_1_2, RecordingDatabase.MIGRATION_2_3,
                    RecordingDatabase.MIGRATION_3_4).build()
            try {
                val result = requireNotNull(RecordingRepository(database).detail("old").first()).result()
                assertNull(result.session.playbackAtStart)
                assertNull(result.session.speechAnalysisEnabled)
                assertFalse(result.session.clipsEnabled)
                assertNull(result.statistics.sleepTalking)
                assertEquals(400L, result.statistics.snoringMs)
                assertEquals(200L, result.gapMs)
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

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
            repository.start(RecordingSession("interrupted", "", 3000, p90Dbfs = -45.0, inputRoute = "mic",
                speechAnalysisEnabled = true, playbackAtStart = PlaybackStatus.ACTIVE))
            val speech = RecordingEvent("interrupted", 300, 900, "SUSPECTED_SLEEP_TALKING", -21.0, "yamnet", 0.7f)
            repository.save(speech, 1000, 1000)
            database.recordings().insertClip(RecordingClip("interrupted", 300, 900, 0, 1000, "speech.m4a", 100, 0))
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
            assertEquals(true, interrupted.speechAnalysisEnabled)
            assertEquals(PlaybackStatus.ACTIVE, interrupted.playbackAtStart)
            val recovered = requireNotNull(reopened.detail("interrupted").first())
            assertEquals(listOf(speech), recovered.events)
            assertEquals(1, recovered.clips.single().number)
            assertEquals(600L, recovered.result().statistics.sleepTalking?.durationMs)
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
