package app.sleepmanager.audio

import app.sleepmanager.domain.detection.ClassifiedNoise
import app.sleepmanager.domain.detection.NoiseType

internal const val MAX_DEFERRED_CLIPS = 32

/** 판정이 끝날 때까지 음성 이벤트와 관련 클립을 메모리에 보류한다. */
internal class SpeechGroupGate(
    private val offer: ((NoiseClip) -> Unit)?,
    private val onClipMissed: () -> Unit = {},
    private val durationMs: Long = 10_000,
    private val quietMs: Long = 10_000,
) {
    private val pendingSpeech = mutableListOf<ClassifiedNoise>()
    private val deferredClips = ArrayDeque<NoiseClip>()
    private var missedSpeechClips = 0
    private var lastSpeechEnd: Long? = null
    private var totalSpeechMs = 0L
    private var excluded = false
    private var candidateObservedSpeech = false
    private var candidateExcluded = false

    init {
        require(durationMs > 0 && quietMs > 0)
    }

    suspend fun observeSpeech(
        startMs: Long,
        endMs: Long,
        mediaPlaying: Boolean,
        clips: ClipCapture?,
        emit: suspend (ClassifiedNoise) -> Unit,
    ) {
        if (endMs <= startMs) return
        advance(startMs, emit)
        val previousEnd = lastSpeechEnd ?: startMs
        totalSpeechMs = minOf(durationMs, totalSpeechMs + (endMs - maxOf(startMs, previousEnd)).coerceAtLeast(0))
        lastSpeechEnd = maxOf(previousEnd, endMs)
        candidateObservedSpeech = true
        if (!excluded && (mediaPlaying || totalSpeechMs >= durationMs)) {
            excluded = true
            discardPendingSpeech(clips)
        }
        if (excluded) candidateExcluded = true
    }

    suspend fun advance(timeMs: Long, emit: suspend (ClassifiedNoise) -> Unit) {
        val lastEnd = lastSpeechEnd ?: return
        if (timeMs - lastEnd >= quietMs) finishGroup(emit)
    }

    fun skipMissingTime(missingMs: Long) {
        // 누락된 입력은 실제 무음으로 판단할 수 없다.
        lastSpeechEnd = lastSpeechEnd?.plus(missingMs)
    }

    suspend fun completed(
        event: ClassifiedNoise,
        retained: Boolean,
        clips: ClipCapture?,
        emit: suspend (ClassifiedNoise) -> Unit,
    ) {
        val speech = event.type == NoiseType.SUSPECTED_SLEEP_TALKING
        val keep = retained && !(speech && candidateExcluded)
        if (keep) {
            if (speech && candidateObservedSpeech && lastSpeechEnd != null) {
                pendingSpeech.add(event)
            } else {
                emit(event)
            }
        }
        clips?.completed(event, keep)
        candidateObservedSpeech = false
        candidateExcluded = false
    }

    fun offerClip(clip: NoiseClip) {
        if (pendingSpeech.isEmpty()) {
            offer?.invoke(clip)
        } else if (deferredClips.size < MAX_DEFERRED_CLIPS) {
            // 먼저 시작한 음성의 판정이 끝나야 이후 클립도 발생 순서대로 전달할 수 있다.
            deferredClips.addLast(clip)
        } else if (pendingSpeech.any { it.span == clip.event.span }) {
            missedSpeechClips++
        } else {
            onClipMissed()
        }
    }

    suspend fun finishGroup(emit: suspend (ClassifiedNoise) -> Unit) {
        for (event in pendingSpeech) emit(event)
        pendingSpeech.clear()
        repeat(missedSpeechClips) { onClipMissed() }
        missedSpeechClips = 0
        flushClips()
        lastSpeechEnd = null
        totalSpeechMs = 0
        excluded = false
    }

    private fun discardPendingSpeech(clips: ClipCapture?) {
        val spans = pendingSpeech.mapTo(mutableSetOf()) { it.span }
        deferredClips.removeAll { it.event.span in spans }
        for (span in spans) clips?.discard(span)
        pendingSpeech.clear()
        missedSpeechClips = 0
        flushClips()
    }

    private fun flushClips() {
        while (deferredClips.isNotEmpty()) offer?.invoke(deferredClips.removeFirst())
    }
}
