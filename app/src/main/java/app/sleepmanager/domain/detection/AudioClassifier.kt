package app.sleepmanager.domain.detection

import app.sleepmanager.domain.audio.MAX_DBFS
import app.sleepmanager.domain.audio.PCM_FRAME_DURATION_MS

internal const val SNORING_SCORE_THRESHOLD = 0.5f

internal const val SPEECH_SCORE_THRESHOLD = 0.5f

internal data class AudioPrediction(
    val offsetMs: Long,
    val durationMs: Long,
    val score: Float,
    val speechScore: Float? = null,
)

internal interface AudioClassifier : AutoCloseable {
    val modelVersion: String
    fun classify(samples: ShortArray): List<AudioPrediction>
}

internal enum class NoiseType { UNCLASSIFIED, SUSPECTED_SNORING, SUSPECTED_SLEEP_TALKING }

internal class UnclassifiedNoisePolicy(
    baselineDbfs: Double,
    marginDb: Double = 20.0,
    minimumDurationMs: Long = 500,
) {
    private val minimumPeakDbfs = (baselineDbfs + marginDb).coerceAtMost(MAX_DBFS)
    private val minimumFrames = (minimumDurationMs + PCM_FRAME_DURATION_MS - 1) / PCM_FRAME_DURATION_MS

    fun retains(event: ClassifiedNoise): Boolean = event.type != NoiseType.UNCLASSIFIED ||
        (event.peakDbfs >= minimumPeakDbfs && event.span.endExclusive - event.span.start >= minimumFrames)
}

internal data class ClassifiedNoise(
    val span: FrameSpan,
    val peakDbfs: Double,
    val modelVersion: String?,
    val snoringScore: Float?,
    val speechScore: Float? = null,
    val continuousSpeechMs: Long = 0,
) {
    val type: NoiseType
        get() = when {
            snoringScore != null && snoringScore >= SNORING_SCORE_THRESHOLD -> NoiseType.SUSPECTED_SNORING
            speechScore != null && speechScore >= SPEECH_SCORE_THRESHOLD -> NoiseType.SUSPECTED_SLEEP_TALKING
            else -> NoiseType.UNCLASSIFIED
        }

    val classificationScore: Float?
        get() = if (type == NoiseType.SUSPECTED_SLEEP_TALKING) speechScore else snoringScore
}
