package app.sleepmanager.domain.session

internal sealed interface FirstDetection {
    data class Detected(val atMs: Long, val elapsedMs: Long) : FirstDetection
    data object NotDetected : FirstDetection
    data object AnalysisDisabled : FirstDetection
    data object NoRecord : FirstDetection
}

internal data class RecordingTimeline(
    val recordingStartedAtMs: Long,
    val firstSnoring: FirstDetection,
    val firstSpeech: FirstDetection,
) {
    companion object {
        fun calculate(
            startedAtMs: Long,
            statistics: RecordingStatistics,
            speechAnalysisEnabled: Boolean?,
        ): RecordingTimeline {
            val firstSnoring = statistics.firstSnoringOffsetMs
            val firstSpeech = statistics.firstSpeechOffsetMs
            return RecordingTimeline(
                recordingStartedAtMs = startedAtMs,
                firstSnoring = when {
                    firstSnoring != null -> FirstDetection.Detected(startedAtMs + firstSnoring, firstSnoring)
                    statistics.validMs <= 0 -> FirstDetection.NoRecord
                    else -> FirstDetection.NotDetected
                },
                firstSpeech = when {
                    firstSpeech != null -> FirstDetection.Detected(startedAtMs + firstSpeech, firstSpeech)
                    speechAnalysisEnabled == false -> FirstDetection.AnalysisDisabled
                    speechAnalysisEnabled == null || statistics.validMs <= 0 -> FirstDetection.NoRecord
                    else -> FirstDetection.NotDetected
                },
            )
        }
    }
}
