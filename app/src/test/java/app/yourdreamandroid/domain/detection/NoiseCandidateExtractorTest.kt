package app.yourdreamandroid.domain.detection

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoiseCandidateExtractorTest {
    @Test
    fun equalityDoesNotCountAndExitRequiresFiveConsecutiveLowerFrames() {
        val extractor = NoiseCandidateExtractor(-30.0, -33.0)
        val levels = listOf(-29.0, -30.0, -29.0, -29.0) +
            List(4) { -34.0 } + listOf(-33.0) + List(5) { -34.0 }

        val output = levels.flatMapIndexed { i, dbfs -> extractor.accept(i.toLong(), dbfs, sample(i)) }
        assertEquals(
            listOf(NoiseCandidateEvent.Completed(FrameSpan(2, 9), -29.0)),
            output.filterIsInstance<NoiseCandidateEvent.Completed>(),
        )
        assertTrue(extractor.finish().isEmpty())
    }

    @Test
    fun singleFrameImpulseIsRejectedAndTwoFramesIncludeThePriorSecond() {
        val extractor = NoiseCandidateExtractor(-30.0, -33.0)
        val levels = List(12) { -50.0 } + listOf(-15.0, -50.0) +
            List(3) { -50.0 } + listOf(-18.0, -19.0) + List(5) { -50.0 }

        val output = levels.flatMapIndexed { i, dbfs -> extractor.accept(i.toLong(), dbfs, sample(i)) }
        val window = output.filterIsInstance<NoiseCandidateEvent.Window>().single()
        assertEquals(FrameSpan(7, 19), window.audio)
        assertEquals(FrameSpan(17, 19), window.newAudio)
        assertArrayEquals(ShortArray(12) { (it + 7).toShort() }, window.samples)
        assertEquals(NoiseCandidateEvent.Completed(FrameSpan(17, 19), -18.0), output.last())
    }

    @Test
    fun longCandidateHasBoundedBufferAndCountsEveryFrameExactlyOnce() {
        val extractor = NoiseCandidateExtractor(-30.0, -33.0)
        val windows = mutableListOf<NoiseCandidateEvent.Window>()
        for (i in 0 until 2_000) {
            windows += extractor.accept(i.toLong(), -20.0, sample(i)).filterIsInstance<NoiseCandidateEvent.Window>()
            assertTrue(extractor.bufferedFrameCount <= 44)
        }
        // 종료 확인 중에도 보류 프레임으로 인해 상한을 넘지 않아야 한다.
        for (i in 2_000 until 2_004) {
            assertTrue(extractor.accept(i.toLong(), -40.0, sample(i)).isEmpty())
            assertTrue(extractor.bufferedFrameCount <= 44)
        }
        val end = extractor.accept(2_004, -40.0, sample(2_004))
        windows += end.filterIsInstance<NoiseCandidateEvent.Window>()
        assertEquals(NoiseCandidateEvent.Completed(FrameSpan(0, 2_000), -20.0), end.last())
        assertTrue(windows.dropLast(1).all { it.samples.size == 30 })
        assertTrue(windows.zipWithNext().all { (a, b) ->
            a.audio.endExclusive - b.audio.start == 10L &&
                a.newAudio.endExclusive == b.newAudio.start
        })
        assertEquals((0L until 2_000L).toList(), windows.flatMap { it.newAudio.start until it.newAudio.endExclusive })
    }

    @Test
    fun gapsAndExplicitFinishClearHistoryAndDoNotEmitOverlapOnlyWindows() {
        val extractor = NoiseCandidateExtractor(
            entryDbfs = -30.0,
            exitDbfs = -33.0,
            settings = CandidateSettings(entryFrames = 1, preRollFrames = 1, windowFrames = 3, overlapFrames = 1),
        )
        extractor.accept(0, -50.0, sample(0))
        extractor.accept(1, -20.0, sample(1))
        val firstWindow = extractor.accept(2, -20.0, sample(2)).single() as NoiseCandidateEvent.Window
        assertEquals(FrameSpan(0, 3), firstWindow.audio)

        val onGap = extractor.accept(5, -20.0, sample(5))
        assertEquals(listOf(NoiseCandidateEvent.Completed(FrameSpan(1, 3), -20.0)), onGap)
        val onFinish = extractor.finish()
        assertEquals(FrameSpan(5, 6), (onFinish.first() as NoiseCandidateEvent.Window).audio)
        assertEquals(NoiseCandidateEvent.Completed(FrameSpan(5, 6), -20.0), onFinish.last())
        assertEquals(0, extractor.bufferedFrameCount)
        assertTrue(extractor.finish().isEmpty())
    }

    private fun sample(index: Int) = shortArrayOf(index.toShort())
}
