package app.sleepmanager.ui.environment

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.domain.calibration.CalibrationProblem
import app.sleepmanager.ui.theme.NightButton
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightOutlinedButton
import app.sleepmanager.ui.theme.NightPanel

@Composable
internal fun InputCheckContent(
    state: EnvironmentUiState,
    onMeasure: (Boolean) -> Unit,
    onCancelInputCheck: () -> Unit,
    onContinueToEnvironment: () -> Unit,
) {
    val reading = state.reading
    val failureMessage = when (reading) {
        EnvironmentReading.NoInput -> R.string.environment_no_input
        EnvironmentReading.InputResponseTooSmall -> R.string.environment_input_response_too_small
        EnvironmentReading.InputError -> R.string.environment_input_error
        else -> null
    }
    val canStart = reading != EnvironmentReading.InputCheckCancelling
    NightPanel {
        Text(stringResource(R.string.environment_check_input), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        Column(Modifier.fillMaxWidth().heightIn(min = 76.dp)) {
            when {
                reading is EnvironmentReading.InputChecked -> {
                    NightLabel(stringResource(R.string.environment_input_check_success), R.drawable.ic_check,
                        MaterialTheme.colorScheme.tertiary)
                    Text(stringResource(R.string.environment_input_check_success_notice))
                }
                reading is EnvironmentReading.Measuring -> Text(stringResource(R.string.environment_clap_now),
                    style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.tertiary)
                reading == EnvironmentReading.InputCheckCancelling -> Text(stringResource(R.string.environment_input_check_cancelling),
                    style = MaterialTheme.typography.titleLarge)
                failureMessage != null -> {
                    Text(stringResource(R.string.environment_input_check_failed), color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(failureMessage))
                }
                else -> Text(stringResource(R.string.environment_input_check_instructions),
                    style = MaterialTheme.typography.titleLarge)
            }
        }
        Text(stringResource(R.string.environment_input_check_note),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            when (reading) {
                is EnvironmentReading.Measuring -> MeasurementProgress(reading)
                is EnvironmentReading.InputChecked -> NightButton(stringResource(R.string.environment_continue_to_measurement),
                    onContinueToEnvironment, R.drawable.ic_arrow_right)
                else -> NightButton(stringResource(if (failureMessage == null) R.string.environment_record_start
                    else R.string.environment_retry_input_check), { onMeasure(true) }, R.drawable.ic_microphone,
                    enabled = canStart)
            }
        }
        when (reading) {
            is EnvironmentReading.Measuring -> NightOutlinedButton(stringResource(R.string.environment_record_cancel),
                onCancelInputCheck, R.drawable.ic_close, destructive = true)
            is EnvironmentReading.InputChecked -> {
                NightOutlinedButton(stringResource(R.string.environment_retry_input_check), { onMeasure(true) }, R.drawable.ic_microphone)
                Text(stringResource(R.string.environment_input_peak, reading.peakDbfs),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> TextButton(onClick = onContinueToEnvironment, enabled = canStart, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.environment_skip_input_check))
            }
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
    val reading = state.reading
    val failureMessage = when (reading) {
        is EnvironmentReading.Invalid -> when (reading.analysis.problem) {
            CalibrationProblem.NoInput -> R.string.environment_no_input
            CalibrationProblem.Clipping -> R.string.environment_clipping
            CalibrationProblem.Unstable -> R.string.environment_unstable
            CalibrationProblem.ThresholdTooHigh -> R.string.environment_threshold_too_high
            CalibrationProblem.InputChanged -> R.string.environment_route_changed
            CalibrationProblem.InputUnknown -> R.string.environment_route_unknown
        }
        EnvironmentReading.NoInput -> R.string.environment_no_input
        EnvironmentReading.InputError -> R.string.environment_input_error
        else -> null
    }
    NightPanel {
        NightLabel(stringResource(stage.instructions), when (stage) {
            EnvironmentStage.Quiet -> R.drawable.ic_wave
            EnvironmentStage.Equipment -> R.drawable.ic_tune
            EnvironmentStage.Bedtime -> R.drawable.ic_night
        })
        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            when {
                reading is EnvironmentReading.Measuring -> NightLabel(stringResource(R.string.environment_measuring),
                    R.drawable.ic_wave, MaterialTheme.colorScheme.tertiary)
                reading is EnvironmentReading.Measured -> NightLabel(stringResource(R.string.environment_stage_done),
                    R.drawable.ic_check, MaterialTheme.colorScheme.tertiary)
                failureMessage != null -> {
                    Text(stringResource(R.string.environment_measure_failed), color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(failureMessage), color = MaterialTheme.colorScheme.error)
                }
                else -> Text(stringResource(R.string.environment_measure_ready),
                    style = MaterialTheme.typography.titleMedium)
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            when (reading) {
                is EnvironmentReading.Measuring -> MeasurementProgress(reading)
                is EnvironmentReading.Measured -> NightButton(
                    stringResource(if (stage == EnvironmentStage.Bedtime) R.string.environment_finish else R.string.environment_next),
                    { onAdvance(false) }, if (stage == EnvironmentStage.Bedtime) R.drawable.ic_check else R.drawable.ic_arrow_right)
                else -> NightButton(stringResource(if (failureMessage == null) R.string.environment_measure else R.string.environment_retry),
                    { onMeasure(false) }, R.drawable.ic_microphone)
            }
        }
        when (reading) {
            is EnvironmentReading.Measuring -> NightOutlinedButton(stringResource(R.string.environment_cancel),
                onCancelMeasurement, R.drawable.ic_close, destructive = true)
            is EnvironmentReading.Measured -> NightOutlinedButton(stringResource(R.string.environment_retry),
                { onMeasure(false) }, R.drawable.ic_wave)
            else -> {
                if (reading is EnvironmentReading.Invalid && reading.analysis.problem == CalibrationProblem.InputChanged) {
                    NightOutlinedButton(stringResource(R.string.environment_restart), onRestart, R.drawable.ic_tune)
                }
                if (stage == EnvironmentStage.Equipment) {
                    TextButton(onClick = { onAdvance(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.environment_skip))
                    }
                }
            }
        }
    }
    when (reading) {
        is EnvironmentReading.Measured -> StageSummary(reading.analysis.summary)
        is EnvironmentReading.Invalid -> reading.analysis.summary?.let { StageSummary(it) }
        else -> Unit
    }
}
