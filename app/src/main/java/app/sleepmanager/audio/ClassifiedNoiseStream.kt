package app.sleepmanager.audio

import android.content.Context
import app.sleepmanager.domain.audio.PCM_FRAME_DURATION_MS
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.detection.AudioClassifier
import app.sleepmanager.domain.detection.ClassifiedNoise
import app.sleepmanager.domain.detection.NoiseCandidateEvent
import app.sleepmanager.domain.detection.AudioPrediction
import app.sleepmanager.domain.detection.SNORING_SCORE_THRESHOLD
import app.sleepmanager.domain.detection.SPEECH_SCORE_THRESHOLD
import app.sleepmanager.domain.detection.UnclassifiedNoisePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.withContext

internal fun Flow<PcmFrame>.classifiedNoise(
    context: Context,
    calibration: Calibration,
    onClip: ((NoiseClip) -> Unit)? = null,
    unclassifiedPolicy: UnclassifiedNoisePolicy? = null,
    excludeLongSpeech: Boolean = false,
    onClipMissed: () -> Unit = {},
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
        val speechGate = if (excludeLongSpeech) SpeechGroupGate(onClip, onClipMissed) else null
        val clips = onClip?.let { ClipCapture(if (speechGate == null) it else speechGate::offerClip) }
        emitAll(noiseCandidates(calibration, clips = clips, trackSpeechGroups = speechGate != null)
            .classifyNoise(classifier, clips, onInference, unclassifiedPolicy, speechGate))
    } finally {
        classifier?.close()
    }
}

/** 후보의 겹친 분석 창의 점수는 최대값으로 합치고 필요 시 음성 그룹을 선별한다. */
internal fun Flow<NoiseCandidateEvent>.classifyNoise(
    classifier: AudioClassifier?,
    clips: ClipCapture? = null,
    onInference: () -> Unit = {},
    unclassifiedPolicy: UnclassifiedNoisePolicy? = null,
    speechGate: SpeechGroupGate? = null,
): Flow<ClassifiedNoise> = flow {
    var score: Float? = null
    var speechScore: Float? = null
    var speechStart = 0L
    var speechEnd = 0L
    var longestSpeech = 0L
    var failed = false
    var completedEnd = 0L
    var analyzedEnd = 0L
    collect { event ->
        when (event) {
            is NoiseCandidateEvent.Window -> if (classifier != null && !failed) {
                // 후보와 창은 시간순으로 전달된다. 이미 처리한 구간의 재전달은 건너뛴다.
                if (event.candidateStart < completedEnd || event.newAudio.endExclusive <= analyzedEnd) return@collect
                analyzedEnd = event.newAudio.endExclusive
                val speechIntervals = if (speechGate == null) null else mutableListOf<Pair<Long, Long>>()
                try {
                    val predictions = withContext(Dispatchers.Default) {
                        classifier.classify(event.samples)
                    }
                    onInference()
                    val fresh = event.predictionsForNewAudio(predictions)
                    // 일부 창만 성공한 경우 이전 창의 점수로 후보 전체를 확정하지 않는다.
                    if (fresh.isEmpty() || fresh.any { it.score !in 0f..1f }) {
                        failed = true
                        return@collect
                    }
                    val previousSnoring = score ?: -1f
                    val previousSpeech = speechScore ?: -1f
                    for (prediction in fresh) {
                        val speech = prediction.speechScore ?: continue
                        if (speech !in 0f..1f) continue
                        speechScore = maxOf(speechScore ?: 0f, speech)
                        if (speech < SPEECH_SCORE_THRESHOLD) continue
                        // 겹친 창과 마지막 패딩을 제외한 연속 음성 구간만 센다.
                        val offset = event.audio.start * PCM_FRAME_DURATION_MS + prediction.offsetMs
                        val start = maxOf(offset, event.newAudio.start * PCM_FRAME_DURATION_MS)
                        val end = minOf(offset + prediction.durationMs, event.newAudio.endExclusive * PCM_FRAME_DURATION_MS)
                        if (end > start) speechIntervals?.add(start to end)
                        if (start > speechEnd) speechStart = start
                        speechEnd = maxOf(speechEnd, end)
                        longestSpeech = maxOf(longestSpeech, speechEnd - speechStart)
                    }
                    val snoring = maxOf(previousSnoring, fresh.maxOf { it.score })
                    score = snoring
                    // 코골이로 판정되면 음성 점수가 더 높아도 코골이 창을 보관한다.
                    val betterWindow = if (snoring >= SNORING_SCORE_THRESHOLD) {
                        snoring > previousSnoring
                    } else {
                        maxOf(snoring, speechScore ?: -1f) > maxOf(previousSnoring, previousSpeech)
                    }
                    if (betterWindow) {
                        clips?.bestWindow(event.candidateStart, event.audio)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed = true
                } catch (_: LinkageError) {
                    failed = true
                }
                if (speechGate != null && !failed) {
                    for ((start, end) in speechIntervals.orEmpty().sortedBy { it.first }) {
                        speechGate.observeSpeech(start, end, event.mediaPlaying, clips) { emit(it) }
                    }
                    speechGate.advance(event.newAudio.endExclusive * PCM_FRAME_DURATION_MS) { emit(it) }
                }
            }
            is NoiseCandidateEvent.Completed -> {
                if (event.span.start < completedEnd) return@collect
                completedEnd = event.span.endExclusive
                val result = ClassifiedNoise(
                    event.span, event.peakDbfs, classifier?.modelVersion,
                    score.takeUnless { failed },
                    speechScore.takeUnless { failed },
                    if (failed) 0L else longestSpeech,
                )
                val retained = unclassifiedPolicy?.retains(result) ?: true
                if (speechGate != null) {
                    speechGate.completed(result, retained, clips) { emit(it) }
                } else {
                    if (retained) emit(result)
                    // 같은 코루틴의 수집기가 이벤트를 DB에 반영한 후 클립을 전달한다.
                    clips?.completed(result, retained)
                }
                score = null
                speechScore = null
                speechStart = 0L
                speechEnd = 0L
                longestSpeech = 0L
                failed = false
            }
            is NoiseCandidateEvent.Progress -> if (speechGate != null) {
                if (event.routeChanged) {
                    speechGate.finishGroup { emit(it) }
                } else {
                    speechGate.skipMissingTime(event.missingFrames * PCM_FRAME_DURATION_MS)
                    speechGate.advance(event.endFrame * PCM_FRAME_DURATION_MS) { emit(it) }
                }
            }
        }
    }
    speechGate?.finishGroup { emit(it) }
}

private fun NoiseCandidateEvent.Window.predictionsForNewAudio(predictions: List<AudioPrediction>): List<AudioPrediction> {
    // 분석 창 내부에서 새 오디오 구간과 겹치는 예측만 점수 집계에 반영한다.
    val newStartMs = (newAudio.start - audio.start) * PCM_FRAME_DURATION_MS
    val newEndMs = (newAudio.endExclusive - audio.start) * PCM_FRAME_DURATION_MS
    return predictions.filter { it.offsetMs < newEndMs && it.offsetMs + it.durationMs > newStartMs }
}
