package app.sleepmanager.ui.environment

import app.sleepmanager.domain.calibration.CalibrationFrame
import app.sleepmanager.domain.calibration.CalibrationProblem
import app.sleepmanager.domain.calibration.StageAnalysis
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvironmentMeasurementTest {
    @Test
    fun inputPreparationCanBeSkippedAndResetWithoutCapture() {
        val model = EnvironmentViewModel { error("unexpected capture") }
        assertTrue(model.state.value.inputCheckPending)
        model.measure(inputCheck = false)
        model.advance(skip = true)
        assertEquals(EnvironmentReading.InputCheckReady, model.state.value.reading)
        assertTrue(model.state.value.accepted.isEmpty())

        model.continueToEnvironment()
        assertFalse(model.state.value.inputCheckPending)
        assertEquals(EnvironmentStage.Quiet, model.state.value.stage)
        assertEquals(EnvironmentReading.Ready, model.state.value.reading)
        model.measure(inputCheck = true)
        assertEquals(EnvironmentReading.Ready, model.state.value.reading)

        model.reset()
        assertTrue(model.state.value.inputCheckPending)
        assertEquals(EnvironmentReading.InputCheckReady, model.state.value.reading)
    }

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
    fun inputCheckDistinguishesSilenceConstantNoiseAndTransientResponse() {
        val silent = CalibrationFrame(-120.0, 1600, 0, "test:1")
        val quiet = silent.copy(dbfs = -65.0)
        val peak = silent.copy(dbfs = -20.0)
        assertEquals(EnvironmentReading.NoInput,
            measurementReading(List(30) { silent }, true, EnvironmentStage.Quiet, null))
        assertEquals(EnvironmentReading.InputResponseTooSmall,
            measurementReading(List(30) { quiet }, true, EnvironmentStage.Quiet, null))
        assertEquals(EnvironmentReading.InputChecked(-20.0),
            measurementReading(List(29) { quiet } + peak, true, EnvironmentStage.Quiet, null))
    }

    @Test
    fun inputCheckRequiresTenDbAboveMedian() {
        val background = CalibrationFrame(-60.0, 1600, 0, "test:1")
        val backgroundFrames = List(29) { background }
        assertEquals(EnvironmentReading.InputResponseTooSmall,
            measurementReading(backgroundFrames + background.copy(dbfs = -50.1), true, EnvironmentStage.Quiet, null))
        assertEquals(EnvironmentReading.InputChecked(-50.0),
            measurementReading(backgroundFrames + background.copy(dbfs = -50.0), true, EnvironmentStage.Quiet, null))
        val mixedLevels = List(15) { background } + List(15) { background.copy(dbfs = -40.0) }
        assertEquals(EnvironmentReading.InputChecked(-40.0),
            measurementReading(mixedLevels, true, EnvironmentStage.Quiet, null))
    }

    @Test
    fun inputCheckAndStageRouteValidationRemainSeparate() {
        val frames = listOf(CalibrationFrame(-40.0, 1600, 0, "test:2"))
        val inputFrames = List(29) { frames.single().copy(dbfs = -60.0) } + frames
        assertEquals(EnvironmentReading.InputChecked(-40.0), measurementReading(inputFrames, true, EnvironmentStage.Quiet, "test:1"))
        val invalid = measurementReading(frames, false, EnvironmentStage.Bedtime, "test:1") as EnvironmentReading.Invalid
        assertEquals(CalibrationProblem.InputChanged, invalid.analysis.problem)
        assertEquals(StageAnalysis.Valid(invalid.analysis.summary!!, "test:2"),
            (measurementReading(frames, false, EnvironmentStage.Bedtime, "test:2") as EnvironmentReading.Measured).analysis)
    }
}
