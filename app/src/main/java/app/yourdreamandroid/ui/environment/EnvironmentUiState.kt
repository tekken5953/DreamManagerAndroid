package app.yourdreamandroid.ui.environment

import androidx.annotation.StringRes
import app.yourdreamandroid.R
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.calibration.StageAnalysis
import app.yourdreamandroid.domain.calibration.SplReference

internal enum class EnvironmentStage(
    @get:StringRes val title: Int,
    @get:StringRes val instructions: Int,
) {
    Quiet(R.string.environment_quiet, R.string.environment_quiet_instructions),
    Equipment(R.string.environment_equipment, R.string.environment_equipment_instructions),
    Bedtime(R.string.environment_bedtime, R.string.environment_bedtime_instructions),
}

internal sealed interface EnvironmentReading {
    data object Ready : EnvironmentReading
    data object InputCheckReady : EnvironmentReading
    data object InputCheckCancelling : EnvironmentReading
    data class Measuring(val inputCheck: Boolean, val frames: Int, val total: Int) : EnvironmentReading
    data class Measured(val analysis: StageAnalysis.Valid) : EnvironmentReading
    data class Invalid(val analysis: StageAnalysis.Invalid) : EnvironmentReading
    data class InputChecked(val peakDbfs: Double) : EnvironmentReading
    data object NoInput : EnvironmentReading
    data object InputError : EnvironmentReading
}

internal data class EnvironmentUiState(
    val stage: EnvironmentStage? = EnvironmentStage.Quiet,
    val reading: EnvironmentReading = EnvironmentReading.Ready,
    // 사용자가 다음 단계로 넘어갈 때 확정한 요약값만 유지한다.
    val accepted: Map<EnvironmentStage, StageAnalysis.Valid> = emptyMap(),
    val saveStatus: CalibrationSaveStatus = CalibrationSaveStatus.Idle,
) {
    val proposal: Calibration?
        get() = accepted[EnvironmentStage.Bedtime]?.let {
            Calibration.from(it.summary.p90Dbfs, it.inputRoute)
        }

    val observedRoute: String?
        get() = (reading as? EnvironmentReading.Measured)?.analysis?.inputRoute
            ?: accepted.values.lastOrNull()?.inputRoute

    fun calibrationWithReference(referenceSplDb: Double?): Calibration? {
        val proposed = proposal ?: return null
        val reference = referenceSplDb?.let {
            val median = accepted[EnvironmentStage.Bedtime]?.summary?.medianDbfs ?: return null
            SplReference.from(median, it) ?: return null
        }
        return Calibration.from(proposed.p90Dbfs, proposed.inputRoute, reference)
    }
}

internal enum class CalibrationSaveStatus { Idle, Saving, Saved, Failed }
