package app.sleepmanager.domain.detection

import app.sleepmanager.domain.audio.PCM_FRAMES_PER_SECOND
import app.sleepmanager.domain.detection.NoiseType.SUSPECTED_SLEEP_TALKING
import app.sleepmanager.domain.detection.NoiseType.SUSPECTED_SNORING
import app.sleepmanager.domain.detection.NoiseType.UNCLASSIFIED

private const val CAPACITY = 50
private const val SNORING_MIN = 15
private const val SPEECH_MIN = 10
private const val UNCERTAIN_MAX = 5
private const val REPLACEMENT_LIMIT = 100

/** 한 세션에서 발생 순서대로 확정된 후보를 한 번씩 처리한다. */
internal class ClipSelector {
    private val retained = mutableListOf<ClassifiedNoise>()
    private var lastEnd = 0L
    private var snoringCount = 0L
    private var speechCount = 0L
    private var replacements = 0

    inline fun consider(event: ClassifiedNoise, save: (replaced: FrameSpan?) -> Boolean) {
        if (event.span.start < lastEnd || event.span.endExclusive <= event.span.start) return
        lastEnd = event.span.endExclusive
        when (event.type) {
            SUSPECTED_SNORING -> snoringCount++
            SUSPECTED_SLEEP_TALKING -> speechCount++
            UNCLASSIFIED -> Unit // 녹음 파이프라인에서 큰 미분류 소음만 전달한다.
        }
        val replaced = eviction(retained + event)
        if (replaced == event) return
        if (replaced != null) {
            val minimum = when (event.type) {
                SUSPECTED_SNORING -> SNORING_MIN
                SUSPECTED_SLEEP_TALKING -> SPEECH_MIN
                UNCLASSIFIED -> 0
            }
            if (replacements >= REPLACEMENT_LIMIT && retained.count { it.type == event.type } >= minimum) return
            replacements++
        }
        if (save(replaced?.span)) {
            if (replaced != null) retained.remove(replaced)
            retained.add(event)
        }
    }

    // 새 후보를 더한 뒤 한 자리만 비운다. 동점이면 먼저 확보한 클립을 남긴다.
    private fun eviction(events: List<ClassifiedNoise>): ClassifiedNoise? {
        val uncertain = events.filter { it.type == UNCLASSIFIED }
        if (uncertain.size > UNCERTAIN_MAX) return uncertain.asReversed().minBy { it.peakDbfs }
        if (events.size <= CAPACITY) return null

        val snoring = events.filter { it.type == SUSPECTED_SNORING }
        val speech = events.filter { it.type == SUSPECTED_SLEEP_TALKING }
        val slots = CAPACITY - uncertain.size
        val guaranteedSnoring = minOf(snoring.size, SNORING_MIN)
        val guaranteedSpeech = minOf(speech.size, SPEECH_MIN)
        val remaining = slots - guaranteedSnoring - guaranteedSpeech
        val total = snoringCount + speechCount
        // 두 유형의 최대 나머지 방식. 정확히 절반이면 코골이에 배정한다.
        val extra = ((remaining * snoringCount + total / 2) / total).toInt()
        val target = (guaranteedSnoring + extra).coerceIn(slots - speech.size, snoring.size)
        if (snoring.size > target) return weakestSnoring(snoring)
        return speech.asReversed().minWith(compareBy<ClassifiedNoise> { it.speechScore }
            .thenBy { it.continuousSpeechMs }
            .thenBy { it.span.endExclusive - it.span.start })
    }

    private fun weakestSnoring(snoring: List<ClassifiedNoise>): ClassifiedNoise {
        val target = snoring.size - 1
        val quotas = quotas(target)
        val selected = linkedSetOf<ClassifiedNoise>()
        val byScore = snoring.sortedByDescending { it.snoringScore }
        // 입력 순서를 유지하는 정렬로 동점일 때 먼저 발생한 이벤트를 선택한다.
        fun takeAvailable(ranked: List<ClassifiedNoise>, count: Int) {
            selected.addAll(ranked.filterNot { it in selected }.take(count))
        }
        takeAvailable(byScore, quotas[0])
        takeAvailable(snoring.sortedByDescending { it.peakDbfs }, quotas[1])
        takeAvailable(snoring.sortedByDescending { it.span.endExclusive - it.span.start }, quotas[2])
        takeAvailable(snoring.sortedBy { it.snoringScore }, quotas[3])

        fun hour(noise: ClassifiedNoise) = noise.span.start / (3600 * PCM_FRAMES_PER_SECOND)
        val represented = selected.mapTo(mutableSetOf(), ::hour)
        takeAvailable(byScore.filter { represented.add(hour(it)) }, quotas[4])
        takeAvailable(byScore, target - selected.size)
        return snoring.first { it !in selected }
    }

    private fun quotas(target: Int): List<Int> {
        val shares = listOf(30, 20, 10, 20, 20).map { it * target }
        val counts = shares.map { it / 100 }.toMutableList()
        val order = shares.indices.sortedByDescending { shares[it] % 100 }
        for (index in order.take(target - counts.sum())) counts[index]++
        return counts
    }
}
