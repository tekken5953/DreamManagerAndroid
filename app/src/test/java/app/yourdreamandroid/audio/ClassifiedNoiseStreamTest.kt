package app.yourdreamandroid.audio

import app.yourdreamandroid.domain.detection.AudioClassifier
import app.yourdreamandroid.domain.detection.FrameSpan
import app.yourdreamandroid.domain.detection.NoiseCandidateEvent
import app.yourdreamandroid.domain.detection.NoiseType
import app.yourdreamandroid.domain.detection.SnoringPrediction
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassifiedNoiseStreamTest {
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
                SnoringPrediction(0, 975, 0.99f),
                SnoringPrediction(1000, 975, 0.3f),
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
            override fun classify(samples: ShortArray): List<SnoringPrediction> = error("inference failed")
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
            override fun classify(samples: ShortArray): List<SnoringPrediction> {
                if (calls++ == 0) throw UnsatisfiedLinkError("inference unavailable")
                return listOf(SnoringPrediction(0, 975, 0.8f))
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
            override fun classify(samples: ShortArray) = listOf(SnoringPrediction(0, 975, 0.5f))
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
