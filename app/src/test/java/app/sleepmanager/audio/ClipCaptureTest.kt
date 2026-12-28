package app.sleepmanager.audio

import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.detection.AudioClassifier
import app.sleepmanager.domain.detection.ClassifiedNoise
import app.sleepmanager.domain.detection.ClipSelector
import app.sleepmanager.domain.detection.FrameSpan
import app.sleepmanager.domain.detection.AudioPrediction
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.detection.UnclassifiedNoisePolicy
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ClipCaptureTest {
    private fun event(index: Int, score: Float = 0.8f): ClassifiedNoise {
        val start = index * 10L
        return ClassifiedNoise(FrameSpan(start, start + 2), -20.0, "test", score)
    }

    @Test
    fun targetsAndDuplicates() {
        val selector = ClipSelector()
        val saved = mutableSetOf<FrameSpan>()
        for (i in 1..900) {
            val candidate = event(i)
            selector.consider(candidate) { old ->
                assertNull(old)
                saved.add(candidate.span)
            }
            selector.consider(candidate) { error("duplicate") }
            assertEquals(minOf(i, 50), saved.size)
        }
    }

    @Test
    fun rejectionPreservesExistingClipAndReplacementLimitIncludesFailures() {
        val selector = ClipSelector()
        repeat(50) { selector.consider(event(it)) { true } }
        var attempts = 0
        for (i in 50..170) {
            selector.consider(event(i, 0.49f)) { old ->
                assertEquals(event(49).span, old)
                attempts++
                false
            }
        }
        assertEquals(100, attempts)
        var protected = 0
        repeat(11) { offset ->
            selector.consider(event(171 + offset, 0.1f).copy(speechScore = 0.8f)) { old ->
                assertNotNull(old)
                protected++
                true
            }
        }
        assertEquals(10, protected)
    }

    @Test
    fun prefersHighScoreAndNewHours() {
        val selector = ClipSelector()
        repeat(50) { selector.consider(event(it + 1)) { true } }
        var changes = 0
        for (candidate in listOf(event(52, 0.99f), event(3600, 0.7f))) {
            selector.consider(candidate) { old ->
                assertNotNull(old)
                changes++
                true
            }
        }
        assertEquals(2, changes)
    }

    @Test
    fun recordingPolicyKeepsOnlyLoudEnoughUnclassifiedEventsButPreservesDetectedTypes() = runBlocking {
        val clips = mutableListOf<NoiseClip>()
        val capture = ClipCapture { clips.add(it) }
        val calibration = requireNotNull(Calibration.from(-50.0, "mic"))
        val classifier = object : AudioClassifier {
            override val modelVersion = "test"
            override fun close() = Unit
            override fun classify(samples: ShortArray): List<AudioPrediction> = listOf(
                AudioPrediction(0, 3000, if (samples.first() == 3.toShort()) 0.5f else 0.1f,
                    if (samples.first() == 4.toShort()) 0.5f else 0.1f),
            )
        }
        val frames = listOf(-31.0 to 5, -30.0 to 4, -30.0 to 5, -43.0 to 2, -43.0 to 2)
            .flatMapIndexed { index, (peak, length) ->
                List(length) { offset -> PcmFrame(shortArrayOf(index.toShort()), peak, "mic", index * 100L + offset) }
            }
        val results = frames.asFlow().noiseCandidates(calibration, clips = capture)
            .classifyNoise(classifier, capture, unclassifiedPolicy = UnclassifiedNoisePolicy(calibration.p90Dbfs))
            .toList()
        assertEquals(listOf(FrameSpan(200, 205), FrameSpan(300, 302), FrameSpan(400, 402)), results.map { it.span })
        assertEquals(listOf(NoiseType.UNCLASSIFIED, NoiseType.SUSPECTED_SNORING, NoiseType.SUSPECTED_SLEEP_TALKING), results.map { it.type })
        assertEquals(results, clips.map { it.event })
    }

    private fun capture(indices: List<Int>, loud: IntRange, peak: Int = 0, speech: Boolean = false): List<NoiseClip> = runBlocking {
        val result = mutableListOf<NoiseClip>()
        val clips = ClipCapture { clip -> result.add(clip) }
        val classifier = object : AudioClassifier {
            override val modelVersion = "test"
            override fun close() = Unit
            override fun classify(samples: ShortArray): List<AudioPrediction> {
                val score = if (peak.toShort() in samples) 0.99f else 0.8f
                return listOf(if (speech) AudioPrediction(0, 3000, 0.1f, score) else AudioPrediction(0, 3000, score))
            }
        }
        val calibration = requireNotNull(Calibration.from(-36.0, "mic"))
        indices.map { PcmFrame(shortArrayOf(it.toShort()), if (it in loud) -20.0 else -60.0, "mic", it.toLong()) }
            .asFlow().noiseCandidates(calibration, clips = clips).classifyNoise(classifier, clips).toList()
        result
    }

    @Test
    fun shortClipIncludesContextAndFlushesAtGaps() {
        val clip = capture((0..80).toList(), 15..17).single()
        assertEquals(FrameSpan(15, 18), clip.event.span)
        assertEquals(FrameSpan(5, 55), clip.audio)
        assertArrayEquals(ShortArray(50) { (it + 5).toShort() }, clip.samples)
        val split = capture((0..3) + (10..15), 0..15)
        assertEquals(listOf(FrameSpan(0, 4), FrameSpan(10, 16)), split.map { it.audio })
    }

    @Test
    fun longSpeechUsesSpeechPeakAndCountsOverlapOnlyOnce() {
        val clip = capture((0..249).toList(), 0..249, 220, speech = true).single()
        assertEquals(NoiseType.SUSPECTED_SLEEP_TALKING, clip.event.type)
        assertEquals(25_000L, clip.event.continuousSpeechMs)
        assertEquals(100, clip.samples.size)
        assertTrue(220.toShort() in clip.samples)
    }

    @Test
    fun longClipKeepsBestWindowWithoutOverlap() {
        for (peak in listOf(10, 130, 248)) {
            val clip = capture((0..249).toList(), 0..249, peak).single()
            assertEquals(100, clip.samples.size)
            assertTrue(peak.toShort() in clip.samples)
            assertArrayEquals(ShortArray(100) { (clip.audio.start + it).toShort() }, clip.samples)
        }
    }
}
