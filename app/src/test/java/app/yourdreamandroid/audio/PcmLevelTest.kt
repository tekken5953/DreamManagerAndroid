package app.yourdreamandroid.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class PcmLevelTest {
    @Test
    fun silenceIsClampedToMinus120Dbfs() {
        assertEquals(-120.0, pcm16Dbfs(ShortArray(1_600)), 1e-9)
    }

    @Test
    fun constantHalfScaleIsAboutMinusSixDbfs() {
        assertEquals(-6.0206, pcm16Dbfs(ShortArray(1_600) { 16_384 }), 1e-4)
    }

    @Test
    fun negativeFullScaleDoesNotOverflow() {
        assertEquals(0.0, pcm16Dbfs(ShortArray(1_600) { Short.MIN_VALUE }), 1e-9)
    }
}
