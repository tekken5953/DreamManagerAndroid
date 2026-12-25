package app.yourdreamandroid.data

import androidx.room.*

/** Room에 저장하는 기존 상태 문자열을 한 곳에서 관리한다. */
internal object RecordingStatus {
    const val RECORDING = "RECORDING"
    const val COMPLETED = "COMPLETED"
    const val INTERRUPTED = "INTERRUPTED"
    const val ERROR = "ERROR"
}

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
    val status: String = RecordingStatus.RECORDING,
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
