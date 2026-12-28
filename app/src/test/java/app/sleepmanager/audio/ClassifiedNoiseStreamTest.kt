package app.sleepmanager.audio

import app.sleepmanager.domain.detection.AudioClassifier
import app.sleepmanager.domain.detection.AudioPrediction
import app.sleepmanager.domain.detection.ClassifiedNoise
import app.sleepmanager.domain.detection.FrameSpan
import app.sleepmanager.domain.detection.NoiseCandidateEvent
import app.sleepmanager.domain.detection.NoiseType
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassifiedNoiseStreamTest {
    private val firstWindow = NoiseCandidateEvent.Window(0, FrameSpan(0, 20), FrameSpan(0, 20), shortArrayOf(1))
    private val secondWindow = NoiseCandidateEvent.Window(0, FrameSpan(10, 30), FrameSpan(20, 30), shortArrayOf(2))
    private val completed = NoiseCandidateEvent.Completed(FrameSpan(0, 30), -20.0)

    @Test
    fun mixedCandidateAndReplayedWindowsProduceOnlyOneSnoringEvent() = runBlocking {
        var calls = 0
        val classifier = object : AudioClassifier {
            override val modelVersion = "test"
            override fun classify(samples: ShortArray): List<AudioPrediction> {
                calls++
                // SELF-10 458548.pcm에서 두 점수의 최대값이 975ms 간격으로 관측됐다.
                return listOf(
                    AudioPrediction(0, 975, 0.95703125f, 0.1f),
                    AudioPrediction(975, 975, 0.1f, 0.73828125f),
                )
            }
            override fun close() = Unit
        }
        val window = firstWindow.copy(audio = completed.span, newAudio = completed.span)
        val result = listOf(window, window, completed, window, completed)
            .asFlow().classifyNoise(classifier).toList().single()
        assertEquals(1, calls)
        assertEquals(NoiseType.SUSPECTED_SNORING, result.type)
        assertEquals(0.95703125f, result.classificationScore)
        assertEquals(0.73828125f, result.speechScore)
    }

    @Test
    fun missingOrInvalidLaterWindowClearsBothPeaksAndNextCandidateRecovers() = runBlocking {
        val next = NoiseCandidateEvent.Window(40, FrameSpan(40, 60), FrameSpan(40, 60), shortArrayOf(3))
        val events = listOf(firstWindow, secondWindow, completed, next, NoiseCandidateEvent.Completed(next.audio, -20.0))
        for (invalid in listOf(emptyList(), listOf(AudioPrediction(1000, 975, Float.NaN, 0.9f)),
            listOf(AudioPrediction(0, 975, 0.9f, 0.9f)))) {
            val classifier = object : AudioClassifier {
                override val modelVersion = "test"
                override fun classify(samples: ShortArray) = when (samples.first().toInt()) {
                    1 -> listOf(AudioPrediction(0, 975, 0.8f, 0.9f))
                    2 -> invalid
                    else -> listOf(AudioPrediction(0, 975, 0.1f, 0.5f))
                }
                override fun close() = Unit
            }
            val results = events.asFlow().classifyNoise(classifier).toList()
            assertEquals(2, results.size)
            assertEquals(NoiseType.UNCLASSIFIED, results.first().type)
            assertNull(results.first().snoringScore)
            assertNull(results.first().speechScore)
            assertEquals(NoiseType.SUSPECTED_SLEEP_TALKING, results.last().type)
        }
    }

    @Test
    fun thresholdTiesAndScoresJustBelowThreshold() {
        val below = Math.nextDown(0.5f)
        val tie = ClassifiedNoise(completed.span, -20.0, "test", 0.5f, 0.5f)
        assertEquals(NoiseType.SUSPECTED_SNORING, tie.type)
        assertEquals(NoiseType.SUSPECTED_SLEEP_TALKING, tie.copy(snoringScore = below).type)
        assertEquals(NoiseType.UNCLASSIFIED, tie.copy(snoringScore = below, speechScore = below).type)
    }

    @Test
    fun speechUsesOnlyNewAudioAndResetsBetweenCandidates() = runBlocking {
        val classifier = object : AudioClassifier {
            override val modelVersion = "test"
            override fun classify(samples: ShortArray) = listOf(
                AudioPrediction(0, 975, 0.1f, 0.99f),
                AudioPrediction(1000, 975, 0.2f, samples.first() / 100f),
            )
            override fun close() = Unit
        }
        val events = listOf(
            NoiseCandidateEvent.Window(10, FrameSpan(0, 20), FrameSpan(10, 20), shortArrayOf(50)),
            NoiseCandidateEvent.Window(10, FrameSpan(10, 30), FrameSpan(20, 30), shortArrayOf(30)),
            NoiseCandidateEvent.Completed(FrameSpan(10, 30), -20.0),
            NoiseCandidateEvent.Window(50, FrameSpan(40, 60), FrameSpan(50, 60), shortArrayOf(49)),
            NoiseCandidateEvent.Completed(FrameSpan(50, 60), -20.0),
        )
        val results = events.asFlow().classifyNoise(classifier).toList()
        assertEquals(NoiseType.SUSPECTED_SLEEP_TALKING, results.first().type)
        assertEquals(0.5f, results.first().classificationScore)
        assertEquals(0.2f, results.first().snoringScore)
        assertEquals(NoiseType.UNCLASSIFIED, results.last().type)
    }

    @Test
    fun snoringWinsEvenWithStrongerSpeechOrMissingSpeech() {
        for (speech in listOf(0.98f, null)) {
            val result = ClassifiedNoise(FrameSpan(0, 10), -20.0, "test", 0.5f, speech)
            assertEquals(NoiseType.SUSPECTED_SNORING, result.type)
            assertEquals(0.5f, result.classificationScore)
        }
    }

    @Test
    fun normalizesPcmWithoutChangingAmplitude() {
        assertArrayEquals(floatArrayOf(-1f, 0f, 0.5f, 32767f / 32768f),
            normalizePcm(shortArrayOf(-32768, 0, 16384, 32767)), 0f)
    }

    @Test
    fun overlappingWindowsProduceOneUnclassifiedCandidateWithNewAudioScore() = runBlocking {
        val classifier = object : AudioClassifier {
            override val modelVersion = "test"
            override fun classify(samples: ShortArray) = listOf(
                AudioPrediction(0, 975, 0.99f),
                AudioPrediction(1000, 975, 0.3f),
            )
            override fun close() = Unit
        }
        val events = listOf(
            NoiseCandidateEvent.Window(10, FrameSpan(0, 20), FrameSpan(10, 20), ShortArray(32_000)),
            NoiseCandidateEvent.Window(10, FrameSpan(10, 30), FrameSpan(20, 30), ShortArray(32_000)),
            NoiseCandidateEvent.Completed(FrameSpan(10, 30), -20.0),
        )
        val result = events.asFlow().classifyNoise(classifier).toList().single()
        assertEquals(FrameSpan(10, 30), result.span)
        assertEquals(0.3f, result.snoringScore)
        assertEquals(NoiseType.UNCLASSIFIED, result.type)
    }

    @Test
    fun unavailableOrFailedModelPreservesCandidate() = runBlocking {
        val events = listOf(
            NoiseCandidateEvent.Window(0, FrameSpan(0, 2), FrameSpan(0, 2), ShortArray(3200)),
            NoiseCandidateEvent.Completed(FrameSpan(0, 2), -15.0),
        )
        val failing = object : AudioClassifier {
            override val modelVersion = "test"
            override fun classify(samples: ShortArray): List<AudioPrediction> = error("inference failed")
            override fun close() = Unit
        }
        for (classifier in listOf(null, failing)) {
            val result = events.asFlow().classifyNoise(classifier).toList().single()
            assertNull(result.snoringScore)
            assertEquals(NoiseType.UNCLASSIFIED, result.type)
            assertEquals(-15.0, result.peakDbfs, 0.0)
        }
    }

    @Test
    fun nativeInferenceFailurePreservesCandidateAndResetsForNextCandidate() = runBlocking {
        var calls = 0
        val classifier = object : AudioClassifier {
            override val modelVersion = "test"
            override fun classify(samples: ShortArray): List<AudioPrediction> {
                if (calls++ == 0) throw UnsatisfiedLinkError("inference unavailable")
                return listOf(AudioPrediction(0, 975, 0.8f))
            }
            override fun close() = Unit
        }
        val events = listOf(
            NoiseCandidateEvent.Window(0, FrameSpan(0, 2), FrameSpan(0, 2), ShortArray(3200)),
            NoiseCandidateEvent.Completed(FrameSpan(0, 2), -15.0),
            NoiseCandidateEvent.Window(10, FrameSpan(10, 12), FrameSpan(10, 12), ShortArray(3200)),
            NoiseCandidateEvent.Completed(FrameSpan(10, 12), -20.0),
        )
        val results = events.asFlow().classifyNoise(classifier).toList()
        assertEquals(2, results.size)
        assertNull(results[0].snoringScore)
        assertEquals(NoiseType.UNCLASSIFIED, results[0].type)
        assertEquals(NoiseType.SUSPECTED_SNORING, results[1].type)
    }

    @Test
    fun candidateAtThresholdIsSuspectedSnoring() = runBlocking {
        val classifier = object : AudioClassifier {
            override val modelVersion = "test"
            override fun classify(samples: ShortArray) = listOf(AudioPrediction(0, 975, 0.5f))
            override fun close() = Unit
        }
        val events = listOf(
            NoiseCandidateEvent.Window(0, FrameSpan(0, 10), FrameSpan(0, 10), ShortArray(16000)),
            NoiseCandidateEvent.Completed(FrameSpan(0, 10), -20.0),
        )
        val result = events.asFlow().classifyNoise(classifier).toList().single()
        assertEquals(NoiseType.SUSPECTED_SNORING, result.type)
    }
}
