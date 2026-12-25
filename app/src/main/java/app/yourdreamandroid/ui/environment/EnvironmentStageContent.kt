package app.yourdreamandroid.ui.environment

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.R
import app.yourdreamandroid.ui.theme.NightButton
import app.yourdreamandroid.ui.theme.NightLabel
import app.yourdreamandroid.ui.theme.NightOutlinedButton
import app.yourdreamandroid.ui.theme.NightPanel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import app.yourdreamandroid.domain.calibration.CalibrationProblem

@Composable
internal fun ColumnScope.InputCheckContent(
    state: EnvironmentUiState,
    inputMeasurement: EnvironmentReading.Measuring?,
    onMeasure: (Boolean) -> Unit,
    onCancelInputCheck: () -> Unit,
    onCancelMeasurement: () -> Unit,
) {
    NightPanel {
        Text(stringResource(R.string.environment_check_input), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.environment_input_check_instructions))
    }
    val recording = inputMeasurement != null
    val captureColor by animateColorAsState(
        if (recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        animationSpec = tween(180), label = "inputCheckColor",
    )
    Button(
        onClick = { if (recording) onCancelInputCheck() else onMeasure(true) },
        enabled = state.reading != EnvironmentReading.InputCheckCancelling,
        modifier = Modifier.align(Alignment.CenterHorizontally).size(96.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = captureColor,
            contentColor = if (recording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(
            painterResource(if (recording) R.drawable.ic_stop else R.drawable.ic_microphone),
            contentDescription = stringResource(if (recording) R.string.environment_record_cancel else R.string.environment_record_start),
            modifier = Modifier.size(40.dp),
        )
    }
    if (inputMeasurement != null) {
        Text(stringResource(R.string.environment_clap_now))
        MeasurementProgress(inputMeasurement.frames, inputMeasurement.total)
    } else {
        TextButton(onClick = onCancelMeasurement, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.environment_cancel))
        }
    }
}

@Composable
internal fun StageMeasurementContent(
    state: EnvironmentUiState,
    stage: EnvironmentStage,
    onMeasure: (Boolean) -> Unit,
    onAdvance: (Boolean) -> Unit,
    onPrepareInputCheck: () -> Unit,
    onCancelMeasurement: () -> Unit,
    onRestart: () -> Unit,
) {
    NightPanel {
        NightLabel(stringResource(stage.instructions), when (stage) {
            EnvironmentStage.Quiet -> R.drawable.ic_wave
            EnvironmentStage.Equipment -> R.drawable.ic_tune
            EnvironmentStage.Bedtime -> R.drawable.ic_night
        })
        if (stage == EnvironmentStage.Bedtime) Text(stringResource(R.string.environment_spl_measure_notice),
            style = MaterialTheme.typography.bodySmall)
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
                is EnvironmentReading.InputChecked -> Text(
                    stringResource(R.string.environment_input_peak, reading.peakDbfs),
                )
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
                if (stage == EnvironmentStage.Quiet) {
                    NightOutlinedButton(stringResource(R.string.environment_check_input), onPrepareInputCheck, R.drawable.ic_wave)
                }
                if (stage == EnvironmentStage.Equipment) {
                    TextButton(onClick = { onAdvance(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.environment_skip))
                    }
                }
            }
        }
    }
}
