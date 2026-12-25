package app.yourdreamandroid.domain.calibration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalibrationTest {
    @Test
    fun fixedSamplesUseLinearPercentilesAndThresholdOffsets() {
        val frames = listOf(-50.0, -48.0, -46.0, -44.0, -42.0).map { frame(it) }
        val valid = analyzeStage(frames, finalStage = true) as StageAnalysis.Valid
        val calibration = requireNotNull(Calibration.from(valid.summary.p90Dbfs, valid.inputRoute))

        assertEquals(-46.0, valid.summary.medianDbfs, 1e-9)
        assertEquals(-42.8, valid.summary.p90Dbfs, 1e-9)
        assertEquals(-36.8, calibration.entryDbfs, 1e-9)
        assertEquals(-39.8, calibration.exitDbfs, 1e-9)
    }

    @Test
    fun invalidInputsCannotProduceAUsableStage() {
        assertProblem(CalibrationProblem.NoInput, listOf(frame(-120.0)))
        assertProblem(CalibrationProblem.Clipping, listOf(frame(-35.0).copy(clippedSamples = 16)))
        assertProblem(CalibrationProblem.Unstable, listOf(frame(-60.0), frame(-30.0)))
        assertProblem(CalibrationProblem.ThresholdTooHigh, listOf(frame(-6.0)))
        assertProblem(CalibrationProblem.InputChanged, listOf(frame(-40.0), frame(-40.0).copy(inputRoute = "test:2")))
        assertProblem(CalibrationProblem.InputUnknown, listOf(frame(-40.0).copy(inputRoute = null)))
        assertNull(Calibration.from(-6.0, "test:1"))
        assertNull(Calibration.from(Double.NaN, "test:1"))
    }

    @Test
    fun partiallyUnknownInputRoutesInvalidateEveryStage() {
        for (finalStage in listOf(false, true)) {
            for (unknownRoute in listOf(null, "", " ")) {
                val frames = listOf(frame(-40.0), frame(-40.0).copy(inputRoute = unknownRoute))
                val invalid = analyzeStage(frames, finalStage) as StageAnalysis.Invalid
                assertEquals(CalibrationProblem.InputUnknown, invalid.problem)
                assertEquals(LevelSummary(-40.0, -40.0), invalid.summary)
            }
        }
    }

    private fun assertProblem(expected: CalibrationProblem, frames: List<CalibrationFrame>) {
        assertEquals(expected, (analyzeStage(frames, finalStage = true) as StageAnalysis.Invalid).problem)
    }

    private fun frame(dbfs: Double) = CalibrationFrame(dbfs, 1_600, 0, "test:1")
}
