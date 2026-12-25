package app.yourdreamandroid.ui.session

import app.yourdreamandroid.data.RecordingSession
import app.yourdreamandroid.data.RecordingDetail
import app.yourdreamandroid.domain.detection.NoiseType
import app.yourdreamandroid.domain.session.RecordingStatistics
import app.yourdreamandroid.domain.session.TimeSpan

internal sealed interface RecordLoad<out T> {
    data object Loading : RecordLoad<Nothing>
    data object Failed : RecordLoad<Nothing>
    data class Loaded<T>(val value: T) : RecordLoad<T>
}

internal data class SessionResult(
    val session: RecordingSession,
    val statistics: RecordingStatistics,
    val unclassifiedCount: Int = 0,
    val gapMs: Long = 0,
)

internal fun RecordingDetail.result() = SessionResult(
    session,
    RecordingStatistics.calculate(
        session.validMs,
        events.filter { it.type == NoiseType.SUSPECTED_SNORING.name }.map { TimeSpan(it.startMs, it.endMs) },
        gaps.map { TimeSpan(it.startMs, it.endMs) },
    ),
    events.count { it.type == NoiseType.UNCLASSIFIED.name },
    gaps.sumOf { (it.endMs - it.startMs).coerceAtLeast(0) },
)

internal enum class DeleteStatus { Idle, Deleting, Deleted, Failed }
