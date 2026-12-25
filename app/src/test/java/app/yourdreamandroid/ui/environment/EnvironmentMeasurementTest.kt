package app.yourdreamandroid.ui.environment

import app.yourdreamandroid.domain.calibration.CalibrationFrame
import app.yourdreamandroid.domain.calibration.CalibrationProblem
import app.yourdreamandroid.domain.calibration.StageAnalysis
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

    @Test
    fun inputCheckAndStageRouteValidationRemainSeparate() {
        val frames = listOf(CalibrationFrame(-40.0, 1600, 0, "test:2"))
        assertEquals(EnvironmentReading.InputChecked(-40.0), measurementReading(frames, true, EnvironmentStage.Quiet, "test:1"))
        val invalid = measurementReading(frames, false, EnvironmentStage.Bedtime, "test:1") as EnvironmentReading.Invalid
        assertEquals(CalibrationProblem.InputChanged, invalid.analysis.problem)
        assertEquals(StageAnalysis.Valid(invalid.analysis.summary!!, "test:2"),
            (measurementReading(frames, false, EnvironmentStage.Bedtime, "test:2") as EnvironmentReading.Measured).analysis)
    }
}
