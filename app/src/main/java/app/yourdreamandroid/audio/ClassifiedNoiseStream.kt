package app.yourdreamandroid.audio

import android.content.Context
import app.yourdreamandroid.domain.audio.PCM_FRAME_DURATION_MS
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.detection.AudioClassifier
import app.yourdreamandroid.domain.detection.ClassifiedNoise
import app.yourdreamandroid.domain.detection.NoiseCandidateEvent
import app.yourdreamandroid.domain.detection.SnoringPrediction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

internal fun Flow<PcmFrame>.classifiedNoise(
    context: Context,
    calibration: Calibration,
    onInference: () -> Unit = {},
): Flow<ClassifiedNoise> = flow {
    val classifier = try {
        YamnetAudioClassifier(context)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    } catch (_: LinkageError) {
        null
    }
    try {
        emitAll(noiseCandidates(calibration).classifyNoise(classifier, onInference))
    } finally {
        classifier?.close()
    }
}.flowOn(Dispatchers.Default)

/** 후보당 한 결과를 내보내고 겹친 분석 창의 점수는 최대값으로 합친다. */
internal fun Flow<NoiseCandidateEvent>.classifyNoise(
    classifier: AudioClassifier?,
    onInference: () -> Unit = {},
): Flow<ClassifiedNoise> = flow {
    var score: Float? = null
    var failed = false
    collect { event ->
        when (event) {
            is NoiseCandidateEvent.Window -> if (classifier != null && !failed) {
                try {
                    val predictions = withContext(Dispatchers.Default) {
                        classifier.classify(event.samples)
                    }
                    onInference()
                    val newScore = event.scoreForNewAudio(predictions)
                    if (newScore != null) score = maxOf(score ?: 0f, newScore)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed = true
                } catch (_: LinkageError) {
                    failed = true
                }
            }
            is NoiseCandidateEvent.Completed -> {
                emit(ClassifiedNoise(
                    event.span, event.peakDbfs, classifier?.modelVersion,
                    score.takeUnless { failed },
                ))
                score = null
                failed = false
            }
        }
    }
}

private fun NoiseCandidateEvent.Window.scoreForNewAudio(predictions: List<SnoringPrediction>): Float? {
    // 분석 창 내부에서 새 오디오 구간과 겹치는 예측만 점수 집계에 반영한다.
    val newStartMs = (newAudio.start - audio.start) * PCM_FRAME_DURATION_MS
    val newEndMs = (newAudio.endExclusive - audio.start) * PCM_FRAME_DURATION_MS
    return predictions.filter { it.offsetMs < newEndMs && it.offsetMs + it.durationMs > newStartMs }
        .maxOfOrNull { it.score }
}
