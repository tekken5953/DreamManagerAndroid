package app.sleepmanager.ui.session

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sleepmanager.ui.theme.NightButton
import app.sleepmanager.ui.theme.NightHeading
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightOutlinedButton
import app.sleepmanager.ui.theme.NightPanel
import app.sleepmanager.ui.theme.NightScrollContent
import app.sleepmanager.R
import app.sleepmanager.domain.calibration.Calibration

@Composable
internal fun SessionScreen(
    onStart: () -> Unit,
    onEnvironment: () -> Unit,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
    savedCalibration: Calibration? = null,
    onAppInfo: (() -> Unit)? = null,
    clipChoice: ClipChoice = ClipChoice(),
    onClipSettings: (() -> Unit)? = null,
    onStatistics: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxSize()) {
        NightHeading(stringResource(R.string.app_name))
        NightScrollContent(spacing = 16.dp) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
                Column {
                    Image(
                        painterResource(R.drawable.illustration_sleep),
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth().height(148.dp),
                    )
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(if (savedCalibration == null) R.string.session_calibration_required else R.string.session_notice),
                            style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (savedCalibration != null) {
                NightPanel {
                    NightLabel(stringResource(R.string.session_calibration_available), R.drawable.ic_check, MaterialTheme.colorScheme.tertiary)
                    Text(stringResource(R.string.environment_thresholds, savedCalibration.entryDbfs, savedCalibration.exitDbfs),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (savedCalibration == null) {
                NightButton(stringResource(R.string.environment_title), onEnvironment, R.drawable.ic_tune)
                NightButton(stringResource(R.string.session_start), onStart, R.drawable.ic_microphone)
            } else {
                NightButton(stringResource(R.string.session_start), onStart, R.drawable.ic_microphone)
                NightOutlinedButton(stringResource(R.string.environment_title), onEnvironment, R.drawable.ic_tune)
            }
            NightOutlinedButton(stringResource(R.string.history_title), onHistory, R.drawable.ic_history)
            if (onStatistics != null) {
                NightOutlinedButton(stringResource(R.string.period_statistics_title), onStatistics, R.drawable.ic_chart)
            }
            if (onClipSettings != null) {
                val label = when (clipChoice.enabled) {
                    true -> R.string.clip_setting_on
                    false -> R.string.clip_setting_off
                    null -> R.string.clip_setting
                }
                NightOutlinedButton(stringResource(label), onClipSettings, R.drawable.ic_bookmark, enabled = !clipChoice.busy)
            }
            if (onAppInfo != null) {
                TextButton(onClick = onAppInfo, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.app_info_title), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
