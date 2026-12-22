package app.yourdreamandroid.ui.environment

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EnvironmentMeasurementTest {
    @Test
    fun collectsOnlyTheRequestedNumberOfFrames() = runBlocking {
        var framesRead = 0
        val levels = collectEnvironmentLevels(List(120) { -40.0 }.asFlow(), 100) { framesRead++ }
        assertEquals(100, levels.size)
        assertEquals(100, framesRead)
    }

    @Test
    fun rejectsAnIncompleteMeasurement() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { collectEnvironmentLevels(flowOf(-40.0), 100) {} }
        }
    }
}
