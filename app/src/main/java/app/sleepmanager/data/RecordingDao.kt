package app.sleepmanager.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// 종료된 세션의 최종 클립에 최초 한 번만 유형별 발생 순서 번호를 부여한다.
internal const val NUMBER_COMPLETED_CLIPS_SQL = """
    UPDATE clips SET number = (
        SELECT COUNT(*) FROM clips AS earlier
        JOIN events AS earlierEvent ON earlierEvent.sessionId = earlier.sessionId
            AND earlierEvent.startMs = earlier.startMs AND earlierEvent.endMs = earlier.endMs
        WHERE earlier.sessionId = clips.sessionId
            AND earlierEvent.type = (
                SELECT type FROM events WHERE sessionId = clips.sessionId
                    AND startMs = clips.startMs AND endMs = clips.endMs
            )
            AND (earlier.startMs < clips.startMs OR
                (earlier.startMs = clips.startMs AND earlier.endMs <= clips.endMs))
    ) WHERE number = 0 AND sessionId IN (
        SELECT id FROM sessions WHERE status != '${RecordingStatus.RECORDING}'
    )
"""

@Dao
internal interface RecordingDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: RecordingSession): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvent(event: RecordingEvent)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGap(gap: RecordingGap)

    @Insert
    suspend fun insertClip(clip: RecordingClip)

    @Query(NUMBER_COMPLETED_CLIPS_SQL)
    suspend fun numberCompletedClips()

    @Query("SELECT * FROM clips WHERE sessionId = :id")
    suspend fun clips(id: String): List<RecordingClip>

    @Query("SELECT * FROM clips ORDER BY createdAtMs")
    suspend fun allClips(): List<RecordingClip>

    @Query("SELECT id, endedAtMs FROM sessions WHERE endedAtMs IS NOT NULL AND id IN (SELECT sessionId FROM clips)")
    suspend fun clipSessions(): List<ClipSession>

    @Query("DELETE FROM clips WHERE fileName = :fileName")
    suspend fun deleteClip(fileName: String): Int

    @Query("UPDATE sessions SET missedClips = :count WHERE id = :id")
    suspend fun setMissedClips(id: String, count: Int)

    @Query("UPDATE sessions SET elapsedMs = max(elapsedMs, :elapsed), validMs = max(validMs, :valid) WHERE id = :id AND status = '${RecordingStatus.RECORDING}'")
    suspend fun checkpoint(id: String, elapsed: Long, valid: Long)

    @Query("UPDATE sessions SET elapsedMs = :elapsed, validMs = :valid, endedAtMs = :end, status = :status WHERE id = :id AND status = '${RecordingStatus.RECORDING}'")
    suspend fun finish(id: String, elapsed: Long, valid: Long, end: Long, status: String)

    @Query("UPDATE sessions SET status = '${RecordingStatus.INTERRUPTED}', endedAtMs = startedAtMs + elapsedMs WHERE status = '${RecordingStatus.RECORDING}' AND (processId != :processId OR :activeId IS NULL OR id != :activeId)")
    suspend fun recover(processId: String, activeId: String?)

    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC")
    fun sessions(): Flow<List<RecordingSession>>
    @Transaction
    @Query("""
        SELECT * FROM sessions
        WHERE (startedAtMs >= :currentStart AND startedAtMs < :currentEnd)
           OR (startedAtMs >= :previousStart AND startedAtMs < :previousEnd)
        ORDER BY startedAtMs DESC, id
    """)
    fun statisticsRecords(
        currentStart: Long, currentEnd: Long, previousStart: Long, previousEnd: Long,
    ): Flow<List<StatisticsRecord>>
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
