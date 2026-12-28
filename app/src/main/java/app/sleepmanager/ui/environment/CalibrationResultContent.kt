package app.sleepmanager.ui.environment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.ui.theme.NightButton
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightPanel

@Composable
internal fun CalibrationResultContent(state: EnvironmentUiState, onSave: () -> Unit, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val saved = state.saveStatus == CalibrationSaveStatus.Saved
    val proposal = state.proposal
    var expanded by rememberSaveable { mutableStateOf(false) }
    NightPanel {
        ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
            NightLabel(stringResource(if (saved) R.string.environment_setup_saved else R.string.environment_finished),
                R.drawable.ic_check, colors.tertiary)
        }
        if (proposal != null) {
            Text(stringResource(if (saved) R.string.environment_saved_next else R.string.environment_save_next),
                color = colors.onSurfaceVariant)
            when (state.saveStatus) {
                CalibrationSaveStatus.Saving -> NightButton(stringResource(R.string.environment_saving),
                    onSave, R.drawable.ic_check, enabled = false)
                CalibrationSaveStatus.Saved -> NightButton(stringResource(R.string.environment_saved_go_home),
                    onClose, R.drawable.ic_check)
                CalibrationSaveStatus.Idle, CalibrationSaveStatus.Failed -> {
                    if (state.saveStatus == CalibrationSaveStatus.Failed) {
                        Text(stringResource(R.string.environment_save_error), color = colors.error)
                    }
                    NightButton(stringResource(R.string.environment_save), onSave, R.drawable.ic_check)
                }
            }
        }
    }
    NightPanel {
        Text(pluralStringResource(R.plurals.environment_measured_count, state.accepted.size, state.accepted.size),
            style = MaterialTheme.typography.titleMedium)
        EnvironmentStage.entries.forEach { stage ->
            val measured = state.accepted[stage]
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(stage.title), Modifier.weight(1.6f), style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (measured != null) {
                        NightLabel(stringResource(R.string.environment_result_measured), R.drawable.ic_check, colors.tertiary)
                    } else {
                        Text(stringResource(if (stage == EnvironmentStage.Equipment) R.string.environment_result_skipped
                            else R.string.environment_result_unmeasured), color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (expanded) R.string.environment_details_hide else R.string.environment_details_show))
            Icon(painterResource(R.drawable.ic_arrow_right), contentDescription = null,
                modifier = Modifier.rotate(if (expanded) -90f else 90f))
        }
        if (expanded) {
            HorizontalDivider(color = colors.outlineVariant)
            EnvironmentStage.entries.forEach { stage ->
                state.accepted[stage]?.let { measured ->
                    Text(stringResource(stage.title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.environment_stage_stats, measured.summary.medianDbfs, measured.summary.p90Dbfs),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            if (proposal != null) {
                HorizontalDivider(color = colors.outlineVariant)
                Text(stringResource(R.string.environment_thresholds, proposal.entryDbfs, proposal.exitDbfs),
                    style = MaterialTheme.typography.titleMedium, color = colors.primary)
                Text(stringResource(R.string.dbfs_explanation),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
