package app.sleepmanager.ui.environment

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.sleepmanager.R
import app.sleepmanager.ui.theme.NightButton
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightOutlinedButton
import app.sleepmanager.ui.theme.NightPanel

import androidx.compose.material3.TextButton
import app.sleepmanager.domain.calibration.CalibrationProblem

@Composable
internal fun InputCheckContent(
    state: EnvironmentUiState,
    onMeasure: (Boolean) -> Unit,
    onCancelInputCheck: () -> Unit,
    onContinueToEnvironment: () -> Unit,
) {
    val reading = state.reading
    if (reading is EnvironmentReading.InputChecked) {
        NightPanel {
            ProvideTextStyle(MaterialTheme.typography.titleLarge) {
                NightLabel(stringResource(R.string.environment_input_check_success), R.drawable.ic_check,
                    MaterialTheme.colorScheme.tertiary)
            }
            Text(stringResource(R.string.environment_input_check_success_notice))
            Text(stringResource(R.string.environment_input_peak, reading.peakDbfs),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        NightButton(stringResource(R.string.environment_continue_to_measurement), onContinueToEnvironment,
            R.drawable.ic_arrow_right)
        NightOutlinedButton(stringResource(R.string.environment_retry_input_check), { onMeasure(true) }, R.drawable.ic_microphone)
        return
    }
    val failureMessage = when (reading) {
        EnvironmentReading.NoInput -> R.string.environment_no_input
        EnvironmentReading.InputResponseTooSmall -> R.string.environment_input_response_too_small
        EnvironmentReading.InputError -> R.string.environment_input_error
        else -> null
    }
    NightPanel {
        if (failureMessage != null) {
            Text(stringResource(R.string.environment_input_check_failed), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleLarge)
            Text(stringResource(failureMessage))
        } else {
            Text(stringResource(R.string.environment_check_input), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.environment_input_check_instructions))
        }
    }
    val inputMeasurement = reading as? EnvironmentReading.Measuring
    if (inputMeasurement != null) {
        Text(stringResource(R.string.environment_clap_now))
        MeasurementProgress(inputMeasurement.frames, inputMeasurement.total)
        NightOutlinedButton(stringResource(R.string.environment_record_cancel), onCancelInputCheck,
            R.drawable.ic_stop, destructive = true)
    } else {
        val canStart = reading != EnvironmentReading.InputCheckCancelling
        val startLabel = if (failureMessage == null) R.string.environment_record_start else R.string.environment_retry_input_check
        NightButton(stringResource(startLabel), { onMeasure(true) }, R.drawable.ic_microphone,
            enabled = canStart)
        TextButton(onClick = onContinueToEnvironment, enabled = canStart, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.environment_skip_input_check))
        }
    }
}

@Composable
internal fun StageMeasurementContent(
    state: EnvironmentUiState,
    stage: EnvironmentStage,
    onMeasure: (Boolean) -> Unit,
    onAdvance: (Boolean) -> Unit,
    onCancelMeasurement: () -> Unit,
    onRestart: () -> Unit,
) {
    NightPanel {
        NightLabel(stringResource(stage.instructions), when (stage) {
            EnvironmentStage.Quiet -> R.drawable.ic_wave
            EnvironmentStage.Equipment -> R.drawable.ic_tune
            EnvironmentStage.Bedtime -> R.drawable.ic_night
        })
    }

    when (val reading = state.reading) {
        is EnvironmentReading.Measuring -> {
            NightLabel(stringResource(R.string.environment_measuring), R.drawable.ic_wave, MaterialTheme.colorScheme.tertiary)
            MeasurementProgress(reading.frames, reading.total)
            NightOutlinedButton(stringResource(R.string.environment_cancel), onCancelMeasurement, R.drawable.ic_stop, destructive = true)
        }
        else -> {
            when (reading) {
                is EnvironmentReading.Measured -> {
                    NightLabel(stringResource(R.string.environment_stage_done), R.drawable.ic_check, MaterialTheme.colorScheme.tertiary)
                    StageSummary(reading.analysis.summary)
                }
                is EnvironmentReading.Invalid -> {
                    reading.analysis.summary?.let { StageSummary(it) }
                    val message = when (reading.analysis.problem) {
                        CalibrationProblem.NoInput -> R.string.environment_no_input
                        CalibrationProblem.Clipping -> R.string.environment_clipping
                        CalibrationProblem.Unstable -> R.string.environment_unstable
                        CalibrationProblem.ThresholdTooHigh -> R.string.environment_threshold_too_high
                        CalibrationProblem.InputChanged -> R.string.environment_route_changed
                        CalibrationProblem.InputUnknown -> R.string.environment_route_unknown
                    }
                    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
                    if (reading.analysis.problem == CalibrationProblem.InputChanged) {
                        NightOutlinedButton(stringResource(R.string.environment_restart), onRestart, R.drawable.ic_tune)
                    }
                }
                EnvironmentReading.NoInput -> Text(
                    stringResource(R.string.environment_no_input),
                    color = MaterialTheme.colorScheme.error,
                )
                EnvironmentReading.InputError -> Text(
                    stringResource(R.string.environment_input_error),
                    color = MaterialTheme.colorScheme.error,
                )
                else -> Unit
            }

            if (reading is EnvironmentReading.Measured) {
                NightButton(stringResource(if (stage == EnvironmentStage.Bedtime) R.string.environment_finish else R.string.environment_next),
                    { onAdvance(false) }, if (stage == EnvironmentStage.Bedtime) R.drawable.ic_check else R.drawable.ic_arrow_right)
                NightOutlinedButton(stringResource(R.string.environment_retry), { onMeasure(false) }, R.drawable.ic_wave)
            } else {
                val measureLabel = if (reading == EnvironmentReading.NoInput || reading == EnvironmentReading.InputError ||
                    reading is EnvironmentReading.Invalid
                ) {
                    R.string.environment_retry
                } else {
                    R.string.environment_measure
                }
                NightButton(stringResource(measureLabel), { onMeasure(false) }, R.drawable.ic_microphone)
                if (stage == EnvironmentStage.Equipment) {
                    TextButton(onClick = { onAdvance(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.environment_skip))
                    }
                }
            }
        }
    }
}
