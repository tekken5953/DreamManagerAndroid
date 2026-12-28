package app.sleepmanager.audio

import app.sleepmanager.domain.audio.PCM_FRAMES_PER_SECOND
import app.sleepmanager.domain.detection.ClassifiedNoise
import app.sleepmanager.domain.detection.FrameSpan

internal data class NoiseClip(val event: ClassifiedNoise, val audio: FrameSpan, val samples: ShortArray)

/** 선별과 압축은 제한된 대기열을 소비하는 작업자가 담당한다. */
internal class ClipCapture(private val offer: (NoiseClip) -> Unit) {
    private val history = ArrayDeque<ShortArray>()
    private val pending = ArrayDeque<ClassifiedNoise>()
    private var end = 0L
    private var bestStart = 0L
    private val best = mutableListOf<ShortArray>()

    fun frame(index: Long, samples: ShortArray) {
        end = index + 1
        history.addLast(samples)
        // 종료 판정용 무음 프레임까지 포함해 최근 구간을 보관한다.
        if (history.size > MAX_FRAMES + PCM_FRAMES_PER_SECOND) history.removeFirst()
        if (best.isNotEmpty() && best.size < MAX_FRAMES) best.add(samples)
        drain()
    }

    fun bestWindow(candidateStart: Long, window: FrameSpan) {
        bestStart = maxOf(candidateStart - PCM_FRAMES_PER_SECOND, window.endExclusive - MAX_FRAMES, end - history.size)
        best.clear()
        best.addAll(history.drop((bestStart - (end - history.size)).toInt()).take(MAX_FRAMES))
    }

    fun completed(event: ClassifiedNoise, retained: Boolean = true) {
        if (retained) {
            if (event.span.endExclusive - event.span.start > MAX_FRAMES && best.isNotEmpty()) {
                select(event, bestStart, best)
            } else {
                pending.addLast(event)
                drain()
            }
        }
        best.clear()
    }

    fun finishSegment() {
        drain(flush = true)
        history.clear()
        best.clear()
    }

    fun discard(span: FrameSpan) {
        pending.removeAll { it.span == span }
    }

    private fun drain(flush: Boolean = false) {
        while (pending.isNotEmpty()) {
            val event = pending.first()
            val span = event.span
            val start = maxOf(end - history.size, span.start - PCM_FRAMES_PER_SECOND, span.endExclusive - MAX_FRAMES)
            val desiredEnd = minOf(start + MAX_FRAMES, maxOf(start + 5 * PCM_FRAMES_PER_SECOND, span.endExclusive + PCM_FRAMES_PER_SECOND))
            if (!flush && end < desiredEnd) return
            pending.removeFirst()
            val offset = (start - (end - history.size)).toInt()
            val size = (minOf(end, desiredEnd) - start).toInt()
            select(event, start, history.subList(offset, offset + size))
        }
    }

    private fun select(event: ClassifiedNoise, start: Long, frames: List<ShortArray>) {
        val frameSize = frames.first().size
        val samples = ShortArray(frames.size * frameSize)
        frames.forEachIndexed { index, frame -> frame.copyInto(samples, index * frameSize) }
        offer(NoiseClip(event, FrameSpan(start, start + frames.size), samples))
    }

    private companion object {
        const val MAX_FRAMES = 10 * PCM_FRAMES_PER_SECOND
    }
}
