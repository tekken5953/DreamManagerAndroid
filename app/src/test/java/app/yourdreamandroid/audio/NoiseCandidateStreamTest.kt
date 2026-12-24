package app.yourdreamandroid.audio

import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.detection.FrameSpan
import app.yourdreamandroid.domain.detection.NoiseCandidateEvent
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class NoiseCandidateStreamTest {
    @Test
    fun overflowGapSeparatesCandidatesAndKeepsOriginalOffsets() = runBlocking {
        val calibration = requireNotNull(Calibration.from(-36.0, "mic"))
        val events = listOf(0L, 1L, 8L, 9L).map {
            PcmFrame(shortArrayOf(1), -20.0, "mic", it)
        }.asFlow().noiseCandidates(calibration).toList()
        assertEquals(listOf(FrameSpan(0, 2), FrameSpan(8, 10)),
            events.filterIsInstance<NoiseCandidateEvent.Completed>().map { it.span })
    }

    @Test
    fun onlyUsesTheCalibratedInputAndFlushesTheLastCandidate() = runBlocking {
        val calibration = requireNotNull(Calibration.from(-36.0, "microphone:1"))
        // 다른 입력의 큰 소리는 후보를 열거나 두 후보를 연결할 수 없다.
        val routes = listOf("microphone:2", "microphone:2", "microphone:1", "microphone:1", null, "microphone:1", "microphone:1")
        val events = routes.map { PcmFrame(shortArrayOf(1), -20.0, it) }.asFlow().noiseCandidates(calibration).toList()
        assertEquals(
            listOf(FrameSpan(2, 4), FrameSpan(5, 7)),
            events.filterIsInstance<NoiseCandidateEvent.Completed>().map { it.span },
        )
    }
}
