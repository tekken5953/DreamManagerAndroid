package app.sleepmanager.ui.session

import androidx.annotation.StringRes
import app.sleepmanager.R
import app.sleepmanager.data.RecordingSession
import app.sleepmanager.data.RecordingDetail
import app.sleepmanager.data.RecordingClip
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.PlaybackStatus
import app.sleepmanager.domain.session.RecordingStatistics
import app.sleepmanager.domain.session.TimeSpan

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
    val clips: List<ClipItem> = emptyList(),
) {
    val totalClipBytes: Long
        get() = clips.sumOf { it.clip.bytes }

    val showPlaybackWarning: Boolean
        get() = statistics.sleepTalking != null && session.playbackAtStart == PlaybackStatus.ACTIVE

    @get:StringRes
    val hourlyNotice: Int?
        get() = when {
            statistics.hourlyCount != null -> null
            statistics.validMs <= 0 && statistics.sleepTalking != null -> R.string.statistics_unavailable
            else -> R.string.statistics_hourly_insufficient
        }
}

internal data class ClipItem(val clip: RecordingClip, val type: NoiseType, val peakDbfs: Double)

internal fun List<ClipItem>.filtered(type: NoiseType?) =
    filter { type == null || it.type == type }.sortedBy { it.clip.startMs }

internal fun RecordingDetail.result(): SessionResult {
    fun spans(type: NoiseType) = events.filter { it.type == type.name }.map { TimeSpan(it.startMs, it.endMs) }
    // SELF-11의 v1 세션은 분석 설정 없이 음성 이벤트만 저장했을 수 있다.
    val speech = spans(NoiseType.SUSPECTED_SLEEP_TALKING)
    return SessionResult(
        session,
        RecordingStatistics.calculate(
            session.validMs,
            spans(NoiseType.SUSPECTED_SNORING),
            gaps.map { TimeSpan(it.startMs, it.endMs) },
            sleepTalking = speech.takeIf { session.speechAnalysisEnabled == true || it.isNotEmpty() },
        ),
        events.count { it.type == NoiseType.UNCLASSIFIED.name },
        gaps.sumOf { (it.endMs - it.startMs).coerceAtLeast(0) },
        clips.mapNotNull { clip ->
            events.find { it.startMs == clip.startMs && it.endMs == clip.endMs }?.let { event ->
                NoiseType.entries.find { it.name == event.type }?.let { ClipItem(clip, it, event.peakDbfs) }
            }
        }.filtered(null),
    )
}

internal enum class DeleteStatus { Idle, Deleting, Deleted, Failed }
