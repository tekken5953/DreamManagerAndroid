package app.yourdreamandroid.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

internal const val RECORDING_DATABASE = "recordings.db"

@Entity(tableName = "sessions")
internal data class RecordingSession(
    @PrimaryKey val id: String,
    val processId: String,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val elapsedMs: Long = 0,
    val validMs: Long = 0,
    val p90Dbfs: Double,
    val inputRoute: String,
    val status: String = "RECORDING",
)

@Entity(
    tableName = "events",
    primaryKeys = ["sessionId", "startMs", "endMs"],
    foreignKeys = [ForeignKey(entity = RecordingSession::class, parentColumns = ["id"],
        childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
)
internal data class RecordingEvent(
    val sessionId: String,
    val startMs: Long,
    val endMs: Long,
    val type: String,
    val peakDbfs: Double,
    val modelVersion: String?,
    val score: Float?,
)

@Entity(
    tableName = "gaps",
    primaryKeys = ["sessionId", "startMs"],
    foreignKeys = [ForeignKey(entity = RecordingSession::class, parentColumns = ["id"],
        childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
)
internal data class RecordingGap(val sessionId: String, val startMs: Long, val endMs: Long)

internal data class RecordingDetail(
    @Embedded val session: RecordingSession,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val events: List<RecordingEvent>,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val gaps: List<RecordingGap>,
)

@Dao
internal interface RecordingDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: RecordingSession): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(event: RecordingEvent)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGap(gap: RecordingGap)

    @Query("UPDATE sessions SET elapsedMs = max(elapsedMs, :elapsed), validMs = max(validMs, :valid) WHERE id = :id AND status = 'RECORDING'")
    suspend fun checkpoint(id: String, elapsed: Long, valid: Long)

    @Query("UPDATE sessions SET elapsedMs = :elapsed, validMs = :valid, endedAtMs = :end, status = :status WHERE id = :id AND status = 'RECORDING'")
    suspend fun finish(id: String, elapsed: Long, valid: Long, end: Long, status: String)

    @Query("UPDATE sessions SET status = 'INTERRUPTED', endedAtMs = startedAtMs + elapsedMs WHERE status = 'RECORDING' AND (processId != :processId OR :activeId IS NULL OR id != :activeId)")
    suspend fun recover(processId: String, activeId: String?)

    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC")
    fun sessions(): Flow<List<RecordingSession>>
    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id AND status != 'RECORDING'")
    fun detail(id: String): Flow<RecordingDetail?>
    @Query("SELECT * FROM events WHERE sessionId = :id ORDER BY startMs")
    fun events(id: String): Flow<List<RecordingEvent>>
    @Query("SELECT * FROM gaps WHERE sessionId = :id ORDER BY startMs")
    fun gaps(id: String): Flow<List<RecordingGap>>
    @Query("DELETE FROM sessions WHERE id = :id AND status != 'RECORDING'")
    suspend fun delete(id: String): Int
}

@Database(entities = [RecordingSession::class, RecordingEvent::class, RecordingGap::class], version = 1, exportSchema = false)
internal abstract class RecordingDatabase : RoomDatabase() {
    abstract fun recordings(): RecordingDao

    companion object {
        @Volatile private var instance: RecordingDatabase? = null
        fun get(context: Context): RecordingDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, RecordingDatabase::class.java, RECORDING_DATABASE)
                .build().also { instance = it }
        }
    }
}

internal class RecordingRepository(
    private val database: RecordingDatabase,
    private val processId: String = currentProcess,
) {
    private val dao = database.recordings()
    private val lifecycleLock = Mutex()
    private var activeId: String? = null

    suspend fun recover() = lifecycleLock.withLock { dao.recover(processId, activeId) }

    suspend fun start(session: RecordingSession) = lifecycleLock.withLock {
        check(activeId == null)
        database.withTransaction {
            dao.recover(processId, null)
            check(dao.insertSession(session.copy(processId = processId)) != -1L)
        }
        activeId = session.id
    }

    suspend fun checkpoint(id: String, elapsed: Long, valid: Long, gap: RecordingGap? = null) = database.withTransaction {
        gap?.let { dao.insertGap(it) }
        dao.checkpoint(id, elapsed, valid)
    }

    suspend fun save(event: RecordingEvent, elapsed: Long, valid: Long) = database.withTransaction {
        dao.insertEvent(event)
        dao.checkpoint(event.sessionId, elapsed, valid)
    }

    suspend fun finish(id: String, elapsed: Long, valid: Long, end: Long, completed: Boolean) = lifecycleLock.withLock {
        try {
            dao.finish(id, elapsed, valid, end, if (completed) "COMPLETED" else "ERROR")
        } finally {
            if (activeId == id) activeId = null
        }
    }

    fun sessions() = dao.sessions().onStart { recover() }
    fun detail(id: String) = dao.detail(id).onStart { recover() }
    fun events(id: String) = dao.events(id)
    fun gaps(id: String) = dao.gaps(id)
    suspend fun delete(id: String) = dao.delete(id)

    companion object {
        private val currentProcess = UUID.randomUUID().toString()
        @Volatile private var instance: RecordingRepository? = null
        fun get(context: Context): RecordingRepository = instance ?: synchronized(this) {
            instance ?: RecordingRepository(RecordingDatabase.get(context)).also { instance = it }
        }
    }
}
