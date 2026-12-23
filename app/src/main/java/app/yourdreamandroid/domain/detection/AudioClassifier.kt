package app.yourdreamandroid.domain.detection

internal const val AUDIO_SAMPLE_RATE_HZ = 16_000
internal const val SNORING_SCORE_THRESHOLD = 0.5f

/** 모델 점수는 코골이 의심 소리를 판정하는 데 사용한다. */
internal data class SnoringPrediction(val offsetMs: Long, val durationMs: Long, val score: Float)

internal interface AudioClassifier : AutoCloseable {
    val modelVersion: String
    fun classify(samples: ShortArray): List<SnoringPrediction>
}

internal enum class NoiseType { UNCLASSIFIED, SUSPECTED_SNORING }

internal data class ClassifiedNoise(
    val span: FrameSpan,
    val peakDbfs: Double,
    val modelVersion: String?,
    val snoringScore: Float?,
) {
    // 11번 공개 음원 예비 평가에서 사용한 기준. 실제 수면 환경은 15번에서 추가 검증한다.
    val type: NoiseType
        get() = if (snoringScore != null && snoringScore >= SNORING_SCORE_THRESHOLD) {
            NoiseType.SUSPECTED_SNORING
        } else {
            NoiseType.UNCLASSIFIED
        }
}
