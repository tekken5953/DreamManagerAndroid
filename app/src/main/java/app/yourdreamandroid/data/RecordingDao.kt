package app.yourdreamandroid.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
internal interface RecordingDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: RecordingSession): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(event: RecordingEvent)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGap(gap: RecordingGap)

    @Query("UPDATE sessions SET elapsedMs = max(elapsedMs, :elapsed), validMs = max(validMs, :valid) WHERE id = :id AND status = '${RecordingStatus.RECORDING}'")
    suspend fun checkpoint(id: String, elapsed: Long, valid: Long)

    @Query("UPDATE sessions SET elapsedMs = :elapsed, validMs = :valid, endedAtMs = :end, status = :status WHERE id = :id AND status = '${RecordingStatus.RECORDING}'")
    suspend fun finish(id: String, elapsed: Long, valid: Long, end: Long, status: String)

    @Query("UPDATE sessions SET status = '${RecordingStatus.INTERRUPTED}', endedAtMs = startedAtMs + elapsedMs WHERE status = '${RecordingStatus.RECORDING}' AND (processId != :processId OR :activeId IS NULL OR id != :activeId)")
    suspend fun recover(processId: String, activeId: String?)

    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC")
    fun sessions(): Flow<List<RecordingSession>>
    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id AND status != '${RecordingStatus.RECORDING}'")
    fun detail(id: String): Flow<RecordingDetail?>
    @Query("SELECT * FROM events WHERE sessionId = :id ORDER BY startMs")
    fun events(id: String): Flow<List<RecordingEvent>>
    @Query("SELECT * FROM gaps WHERE sessionId = :id ORDER BY startMs")
    fun gaps(id: String): Flow<List<RecordingGap>>
    @Query("DELETE FROM sessions WHERE id = :id AND status != '${RecordingStatus.RECORDING}'")
    suspend fun delete(id: String): Int
}
