package app.yourdreamandroid.ui.environment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.ui.theme.NightHeading
import app.yourdreamandroid.ui.theme.NightPanel
import app.yourdreamandroid.R
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.calibration.CalibrationProblem
import app.yourdreamandroid.domain.calibration.LevelSummary
import app.yourdreamandroid.domain.calibration.SplReference

@Composable
internal fun EnvironmentScreen(
    state: EnvironmentUiState,
    onMeasure: (Boolean) -> Unit,
    onPrepareInputCheck: () -> Unit,
    onAdvance: (Boolean) -> Unit,
    onCancelMeasurement: () -> Unit,
    onCancelInputCheck: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    savedCalibration: Calibration? = null,
    onSave: (Double?) -> Unit = {},
    onRestart: () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        NightHeading(stringResource(R.string.environment_title))
        if (savedCalibration != null && state.observedRoute?.let { it != savedCalibration.inputRoute } == true) {
            Text(stringResource(R.string.environment_recalibrate), color = MaterialTheme.colorScheme.error)
        }
        val stage = state.stage
        if (stage == null) {
            Text(stringResource(R.string.environment_finished), style = MaterialTheme.typography.titleLarge)
            Text(pluralStringResource(R.plurals.environment_measured_count, state.accepted.size, state.accepted.size))
            state.accepted.forEach { (measuredStage, measured) ->
                Text(stringResource(measuredStage.title), style = MaterialTheme.typography.titleMedium)
                StageSummary(measured.summary)
            }
            state.proposal?.let {
                Text(stringResource(R.string.environment_thresholds, it.entryDbfs, it.exitDbfs))
                var referenceText by rememberSaveable { mutableStateOf("") }
                val referenceSpl = referenceText.trim().replace(',', '.').toDoubleOrNull()
                val referenceMedian = state.accepted[EnvironmentStage.Bedtime]?.summary?.medianDbfs
                val referenceValid = referenceText.isBlank() || (referenceSpl != null && referenceMedian != null &&
                    SplReference.from(referenceMedian, referenceSpl) != null)
                val editable = state.saveStatus == CalibrationSaveStatus.Idle || state.saveStatus == CalibrationSaveStatus.Failed
                NightPanel {
                    Text(stringResource(R.string.environment_spl_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.environment_spl_instructions))
                    OutlinedTextField(
                        value = referenceText,
                        onValueChange = { referenceText = it },
                        label = { Text(stringResource(R.string.environment_spl_label)) },
                        placeholder = { Text(stringResource(R.string.environment_spl_example)) },
                        enabled = editable,
                        isError = !referenceValid,
                        supportingText = if (!referenceValid) {{ Text(stringResource(R.string.environment_spl_invalid)) }} else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                when (state.saveStatus) {
                    CalibrationSaveStatus.Saving -> Text(stringResource(R.string.environment_saving))
                    CalibrationSaveStatus.Saved -> Text(stringResource(R.string.environment_calibration_saved))
                    CalibrationSaveStatus.Failed -> Text(
                        stringResource(R.string.environment_save_error),
                        color = MaterialTheme.colorScheme.error,
                    )
                    CalibrationSaveStatus.Idle -> Unit
                }
                if (editable) {
                    Button(onClick = { onSave(referenceSpl) }, enabled = referenceValid, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.environment_save))
                    }
                }
            }
            OutlinedButton(
                onClick = onClose,
                enabled = state.saveStatus != CalibrationSaveStatus.Saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.environment_back))
            }
            return@Column
        }

        Text(
            stringResource(R.string.environment_step, stage.ordinal + 1, EnvironmentStage.entries.size, stringResource(stage.title)),
            style = MaterialTheme.typography.titleLarge,
        )
        val inputMeasurement = (state.reading as? EnvironmentReading.Measuring)?.takeIf { it.inputCheck }
        val checkingInput = state.reading == EnvironmentReading.InputCheckReady ||
            state.reading == EnvironmentReading.InputCheckCancelling || inputMeasurement != null
        if (checkingInput) {
            NightPanel {
                Text(stringResource(R.string.environment_check_input), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.environment_input_check_instructions))
            }
            val recording = inputMeasurement != null
            Button(
                onClick = { if (recording) onCancelInputCheck() else onMeasure(true) },
                enabled = state.reading != EnvironmentReading.InputCheckCancelling,
                modifier = Modifier.align(Alignment.CenterHorizontally).size(96.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (recording) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    contentColor = if (recording) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(0.dp),
            ) {
                Icon(
                    painterResource(if (recording) R.drawable.ic_pause else R.drawable.ic_microphone),
                    contentDescription = stringResource(if (recording) R.string.environment_record_cancel else R.string.environment_record_start),
                    modifier = Modifier.size(40.dp),
                )
            }
            if (inputMeasurement != null) {
                Text(stringResource(R.string.environment_clap_now))
                LinearProgressIndicator(
                    progress = { inputMeasurement.frames.toFloat() / inputMeasurement.total },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                TextButton(onClick = onCancelMeasurement, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.environment_cancel))
                }
            }
            TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.environment_back))
            }
            return@Column
        }
        NightPanel {
            Text(stringResource(stage.instructions))
            if (stage == EnvironmentStage.Bedtime) Text(stringResource(R.string.environment_spl_measure_notice),
                style = MaterialTheme.typography.bodySmall)
        }

        when (val reading = state.reading) {
            is EnvironmentReading.Measuring -> {
                Text(stringResource(R.string.environment_measuring))
                LinearProgressIndicator(
                    progress = { reading.frames.toFloat() / reading.total },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = onCancelMeasurement, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.environment_cancel))
                }
            }
            else -> {
                when (reading) {
                    is EnvironmentReading.Measured -> {
                        Text(stringResource(R.string.environment_stage_done))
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
                            OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.environment_restart))
                            }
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
                    Button(onClick = { onAdvance(false) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (stage == EnvironmentStage.Bedtime) R.string.environment_finish else R.string.environment_next))
                    }
                    OutlinedButton(onClick = { onMeasure(false) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.environment_retry))
                    }
                } else {
                    val measureLabel = if (reading == EnvironmentReading.NoInput || reading == EnvironmentReading.InputError ||
                        reading is EnvironmentReading.Invalid
                    ) {
                        R.string.environment_retry
                    } else {
                        R.string.environment_measure
                    }
                    Button(onClick = { onMeasure(false) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(measureLabel))
                    }
                    if (stage == EnvironmentStage.Quiet) {
                        OutlinedButton(onClick = onPrepareInputCheck, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.environment_check_input))
                        }
                    }
                    if (stage == EnvironmentStage.Equipment) {
                        TextButton(onClick = { onAdvance(true) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.environment_skip))
                        }
                    }
                }
            }
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.environment_back))
        }
    }
}

@Composable
private fun StageSummary(summary: LevelSummary) {
    NightPanel { Text(stringResource(R.string.environment_stage_stats, summary.medianDbfs, summary.p90Dbfs)) }
}
