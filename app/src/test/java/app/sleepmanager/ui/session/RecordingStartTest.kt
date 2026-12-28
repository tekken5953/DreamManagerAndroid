package app.sleepmanager.ui.session

import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.session.PlaybackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingStartTest {
    private val calibration = requireNotNull(Calibration.from(-40.0, "mic"))
    private val starts = mutableListOf<Calibration>()
    private val request = RecordingStart({ starts.isEmpty() }, { true }) { input, status ->
        assertEquals(PlaybackStatus.ACTIVE, status)
        starts.add(input)
    }

    @Test
    fun confirmationKeepsOriginalCalibrationAndStartsOnce() {
        assertFalse(request.request(calibration))
        assertSame(calibration, request.warning.value)
        assertFalse(request.request(requireNotNull(Calibration.from(-35.0, "other"))))
        assertTrue(starts.isEmpty())
        assertTrue(request.confirm())
        assertFalse(request.confirm())
        assertFalse(request.request(calibration))
        assertSame(calibration, starts.single())
        assertNull(request.warning.value)
    }

    @Test
    fun dismissalClearsPendingStart() {
        request.request(calibration)
        request.cancel()
        assertNull(request.warning.value)
        assertFalse(request.confirm())
        assertTrue(starts.isEmpty())
        assertFalse(request.request(calibration))
        assertTrue(request.confirm())
    }

    @Test
    fun inactiveAndUnavailablePlaybackStartNormally() {
        for (fails in listOf(false, true)) {
            val gate = RecordingStart({ starts.isEmpty() }, {
                if (fails) throw SecurityException()
                false
            }) { input, status ->
                assertEquals(if (fails) PlaybackStatus.UNAVAILABLE else PlaybackStatus.INACTIVE, status)
                starts.add(input)
            }
            assertTrue(gate.request(calibration))
            assertFalse(gate.request(calibration))
            assertNull(gate.warning.value)
            assertSame(calibration, starts.single())
            starts.clear()
        }
    }
}
