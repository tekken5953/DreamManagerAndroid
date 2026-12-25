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
import app.yourdreamandroid.ui.theme.NightPanel

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.input.KeyboardType

@Composable
internal fun CalibrationResultContent(state: EnvironmentUiState, onSave: (Double?) -> Unit) {
    NightLabel(stringResource(R.string.environment_finished), R.drawable.ic_check, MaterialTheme.colorScheme.tertiary)
    Text(pluralStringResource(R.plurals.environment_measured_count, state.accepted.size, state.accepted.size))
    state.accepted.forEach { (measuredStage, measured) ->
        Text(stringResource(measuredStage.title), style = MaterialTheme.typography.titleMedium)
        StageSummary(measured.summary)
    }
    state.proposal?.let {
        NightPanel {
            Text(stringResource(R.string.environment_thresholds, it.entryDbfs, it.exitDbfs),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        var referenceText by rememberSaveable { mutableStateOf("") }
        val referenceSpl = referenceText.trim().replace(',', '.').toDoubleOrNull()
        val referenceValid = referenceText.isBlank() || (referenceSpl != null && state.calibrationWithReference(referenceSpl) != null)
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
            CalibrationSaveStatus.Saved -> NightLabel(stringResource(R.string.environment_calibration_saved),
                R.drawable.ic_check, MaterialTheme.colorScheme.tertiary)
            CalibrationSaveStatus.Failed -> Text(
                stringResource(R.string.environment_save_error),
                color = MaterialTheme.colorScheme.error,
            )
            CalibrationSaveStatus.Idle -> Unit
        }
        if (editable) {
            NightButton(stringResource(R.string.environment_save), { onSave(referenceSpl) }, R.drawable.ic_check,
                enabled = referenceValid)
        }
    }
}
