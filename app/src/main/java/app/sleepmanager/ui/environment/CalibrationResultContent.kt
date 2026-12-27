package app.sleepmanager.ui.environment

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.sleepmanager.R
import app.sleepmanager.ui.theme.NightButton
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightPanel

@Composable
internal fun CalibrationResultContent(state: EnvironmentUiState, onSave: () -> Unit, onClose: () -> Unit) {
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
            Text(stringResource(R.string.dbfs_explanation),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when (state.saveStatus) {
            CalibrationSaveStatus.Saving -> Text(stringResource(R.string.environment_saving))
            CalibrationSaveStatus.Saved -> NightButton(stringResource(R.string.environment_saved_go_home), onClose,
                R.drawable.ic_check)
            CalibrationSaveStatus.Failed -> Text(
                stringResource(R.string.environment_save_error),
                color = MaterialTheme.colorScheme.error,
            )
            CalibrationSaveStatus.Idle -> Unit
        }
        if (state.saveStatus == CalibrationSaveStatus.Idle || state.saveStatus == CalibrationSaveStatus.Failed) {
            NightButton(stringResource(R.string.environment_save), onSave, R.drawable.ic_check)
        }
    }
}
