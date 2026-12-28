package app.sleepmanager.data

import androidx.room.*
import app.sleepmanager.domain.session.PlaybackStatus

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
    // v1 기록에는 분석 설정과 기기 재생 상태가 없다.
    val speechAnalysisEnabled: Boolean? = null,
    val playbackAtStart: PlaybackStatus? = null,
    @ColumnInfo(defaultValue = "0") val clipsEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "0") val missedClips: Int = 0,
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

@Entity(
    tableName = "clips",
    primaryKeys = ["sessionId", "startMs", "endMs"],
    foreignKeys = [ForeignKey(entity = RecordingEvent::class,
        parentColumns = ["sessionId", "startMs", "endMs"],
        childColumns = ["sessionId", "startMs", "endMs"], onDelete = ForeignKey.CASCADE)],
)
internal data class RecordingClip(
    val sessionId: String,
    val startMs: Long,
    val endMs: Long,
    val audioStartMs: Long,
    val audioEndMs: Long,
    val fileName: String,
    val bytes: Long,
    val createdAtMs: Long,
    @ColumnInfo(defaultValue = "0") val number: Int = 0,
)

internal data class RecordingDetail(
    @Embedded val session: RecordingSession,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val events: List<RecordingEvent>,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val gaps: List<RecordingGap>,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val clips: List<RecordingClip> = emptyList(),
)
