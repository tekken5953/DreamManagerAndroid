package app.sleepmanager.domain.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipSelectorTest {
    private class Session {
        private val selector = ClipSelector()
        private var index = 0L
        val clips = mutableMapOf<FrameSpan, ClassifiedNoise>()

        fun add(snoring: Float, speech: Float, length: Long = 10, continuous: Long = 500, peakDbfs: Double = -20.0) {
            val span = FrameSpan(index, index + length)
            index = span.endExclusive
            val candidate = ClassifiedNoise(span, peakDbfs, "test", snoring, speech, continuous)
            selector.consider(candidate) { old ->
                if (old != null) requireNotNull(clips.remove(old))
                clips[span] = candidate
                assertTrue(clips.size <= 50)
                true
            }
            selector.consider(candidate) { error("duplicate") }
        }

        fun counts(snoring: Int, speech: Int, uncertain: Int = 0) {
            assertEquals(snoring, clips.values.count { it.type == NoiseType.SUSPECTED_SNORING })
            assertEquals(speech, clips.values.count { it.type == NoiseType.SUSPECTED_SLEEP_TALKING })
            assertEquals(uncertain, clips.values.count { it.type == NoiseType.UNCLASSIFIED })
        }
    }

    @Test fun noReservedSlotsAndLateMinorityProtectedInEitherOrder() {
        val speechFirst = Session()
        val snoringFirst = Session()
        repeat(500) {
            speechFirst.add(0.1f, 0.8f)
            snoringFirst.add(0.8f, 0.1f)
        }
        speechFirst.counts(0, 50)
        snoringFirst.counts(50, 0)
        repeat(3) {
            speechFirst.add(0.5f, 0.9f)
            snoringFirst.add(0.1f, 0.5f)
        }
        speechFirst.counts(3, 47)
        snoringFirst.counts(47, 3)
    }

    @Test fun proportionalRoundingAndReviewQuota() {
        val session = Session()
        repeat(10) {
            session.add(0.8f, 0.1f)
            session.add(0.1f, 0.8f)
        }
        session.counts(10, 10)
        repeat(90) {
            session.add(0.8f, 0.1f)
            session.add(0.1f, 0.8f)
        }
        session.counts(28, 22)
        repeat(5) { session.add(0.1f, 0.4f) }
        session.add(0.1f, 0.1f, peakDbfs = -10.0)
        session.add(0.49f, 0.1f, peakDbfs = -25.0)
        session.counts(25, 20, 5)
        assertTrue(session.clips.values.any { it.type == NoiseType.UNCLASSIFIED && it.peakDbfs == -10.0 })
        assertTrue(session.clips.values.none { it.peakDbfs == -25.0 })
    }

    @Test fun speechRankingPrefersScoreThenContinuityThenDuration() {
        val session = Session()
        repeat(50) { session.add(0f, 0.8f) }
        session.add(0f, 0.9f, continuous = 100)
        session.add(0f, 0.8f, continuous = 900)
        session.add(0f, 0.8f, length = 20)
        session.add(0f, 0.7f, length = 30)
        session.counts(0, 50)
        assertTrue(session.clips.values.any { it.speechScore == 0.9f })
        assertTrue(session.clips.values.any { it.continuousSpeechMs == 900L })
        assertTrue(session.clips.values.any { it.span.endExclusive - it.span.start == 20L })
        assertTrue(session.clips.values.none { it.speechScore == 0.7f })
    }
}
