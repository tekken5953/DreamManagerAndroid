package app.sleepmanager.audio

import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.detection.AudioClassifier
import app.sleepmanager.domain.detection.AudioPrediction
import app.sleepmanager.domain.detection.ClassifiedNoise
import app.sleepmanager.domain.detection.FrameSpan
import app.sleepmanager.domain.detection.NoiseType
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechGroupGateTest {
    private class Scenario {
        private val frames = mutableListOf<PcmFrame>()
        private var index = 0L

        fun voice(count: Int, media: Boolean = false) = append(count, 1, media)
        fun snore(count: Int, media: Boolean = false) = append(count, 2, media)
        fun noise(count: Int) = append(count, 3)
        fun quiet(count: Int, media: Boolean = false) = append(count, 0, media)
        fun missing(count: Int) { index += count }

        private fun append(count: Int, kind: Short, media: Boolean = false): FrameSpan {
            val start = index
            repeat(count) {
                frames.add(PcmFrame(shortArrayOf(kind), if (kind == 0.toShort()) -60.0 else -20.0,
                    "mic", index++, mediaPlaying = media))
            }
            return FrameSpan(start, index)
        }

        fun run(): Result = runBlocking {
            val events = mutableListOf<ClassifiedNoise>()
            val clips = mutableListOf<NoiseClip>()
            var missed = 0
            val gate = SpeechGroupGate(offer = { clip ->
                assertTrue(events.any { it == clip.event })
                clips.add(clip)
            }, onClipMissed = { missed++ })
            val capture = ClipCapture(gate::offerClip)
            val calibration = requireNotNull(Calibration.from(-50.0, "mic"))
            val classifier = object : AudioClassifier {
                override val modelVersion = "test"
                override fun close() = Unit
                override fun classify(samples: ShortArray) = samples.mapIndexed { i, sample ->
                    AudioPrediction(i * 100L, 100, if (sample == 2.toShort()) 0.8f else 0.1f,
                        if (sample == 1.toShort()) 0.8f else 0.1f)
                }
            }
            frames.asFlow().noiseCandidates(calibration, clips = capture, trackSpeechGroups = true)
                .classifyNoise(classifier, capture, speechGate = gate).collect { events.add(it) }
            Result(events.sortedBy { it.span.start }, clips, missed)
        }
    }

    private data class Result(val events: List<ClassifiedNoise>, val clips: List<NoiseClip>, val missed: Int) {
        fun assertRetained(vararg spans: FrameSpan) {
            assertEquals(spans.toList(), events.map { it.span })
            assertEquals(spans.toList(), clips.map { it.event.span })
            assertEquals(0, missed)
        }
    }

    @Test fun shortGroupKeepsEveryCandidateAndPreservesClipOrder() {
        val scenario = Scenario()
        val first = scenario.voice(40)
        scenario.quiet(10)
        val snore = scenario.snore(10)
        scenario.quiet(10)
        val last = scenario.voice(50)
        scenario.quiet(100)
        val result = scenario.run()
        result.assertRetained(first, snore, last)
        assertEquals(NoiseType.SUSPECTED_SNORING, result.events[1].type)
    }

    @Test fun tenSecondsOfVoiceExcludesTheWholeGroupAndCanDetectAnotherThirtyMinutesLater() {
        val scenario = Scenario()
        scenario.voice(40)
        scenario.quiet(30)
        scenario.voice(60)
        scenario.quiet(50)
        scenario.voice(20)
        scenario.quiet(100)
        val short = scenario.voice(20)
        scenario.quiet(18_000)
        scenario.voice(100)
        scenario.quiet(100)
        val after = scenario.voice(30)
        scenario.run().assertRetained(short, after)
    }

    @Test fun deviceMediaIsDetectedAgainAfterLongSilenceEvenForShortVoice() {
        val scenario = Scenario()
        scenario.voice(20, media = true)
        scenario.quiet(660, media = true)
        scenario.voice(30, media = true)
        scenario.quiet(18_000)
        val first = scenario.voice(20)
        scenario.quiet(100)
        scenario.voice(10, media = true)
        scenario.quiet(50)
        scenario.voice(20)
        scenario.quiet(10)
        val snore = scenario.snore(20, media = true)
        scenario.quiet(100)
        val second = scenario.voice(20)
        scenario.run().assertRetained(first, snore, second)
    }

    @Test fun tenSecondsOfQuietSeparatesGroupsAndMissingTimeDoesNotCountAsQuiet() {
        val scenario = Scenario()
        val first = scenario.voice(60)
        scenario.quiet(100)
        val second = scenario.voice(60)
        scenario.quiet(100)
        scenario.voice(60)
        scenario.missing(200)
        scenario.voice(40)
        scenario.quiet(100)
        val last = scenario.voice(20)
        scenario.run().assertRetained(first, second, last)
    }

    @Test fun voiceGroupsResetEvenWithinAnUninterruptedNoiseCandidate() {
        val scenario = Scenario()
        val first = scenario.voice(60)
        scenario.noise(110)
        val last = scenario.voice(60)
        scenario.quiet(100)
        scenario.run().assertRetained(FrameSpan(first.start, last.endExclusive))
    }

    @Test fun boundedClipBufferReportsOnlyClipsFromAcceptedGroups() {
        val accepted = Scenario()
        repeat(MAX_DEFERRED_CLIPS + 3) {
            accepted.voice(2)
            accepted.quiet(10)
        }
        accepted.quiet(100)
        val result = accepted.run()
        assertEquals(MAX_DEFERRED_CLIPS + 3, result.events.size)
        assertEquals(MAX_DEFERRED_CLIPS, result.clips.size)
        assertEquals(3, result.missed)

        val excluded = Scenario()
        repeat(50) {
            excluded.voice(2)
            excluded.quiet(10)
        }
        excluded.run().assertRetained()
    }
}
