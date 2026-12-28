package app.sleepmanager.ui.session

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.session.RecordingMonitor
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.ui.theme.NightHeading
import app.sleepmanager.ui.theme.NightButton
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightPanel

@Composable
internal fun RecordingScreen(
    state: SessionState,
    monitor: RecordingMonitor,
    notificationAccess: PermissionAccess?,
    onNotificationPermission: () -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit,
    completedResult: RecordLoad<SessionResult?>,
    modifier: Modifier = Modifier,
    onStart: (() -> Unit)? = null,
    clips: @Composable (SessionResult) -> Unit = {},
    savedCalibration: Calibration? = null,
    clipChoice: ClipChoice = ClipChoice(),
) {
    val title = when (state) {
        SessionState.Ready, SessionState.Recording, SessionState.Paused, SessionState.Stopping -> R.string.session_ready
        SessionState.Completed -> R.string.session_result
        SessionState.Error -> R.string.session_error
    }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        NightHeading(stringResource(title), when (state) {
            SessionState.Completed -> R.drawable.ic_check
            SessionState.Recording, SessionState.Paused, SessionState.Stopping -> R.drawable.ic_wave
            else -> R.drawable.ic_microphone
        }, onBack = onClose.takeIf { state.canStart })
        when (state) {
            SessionState.Completed -> {
                ResultContent(completedResult)
                (completedResult as? RecordLoad.Loaded)?.value?.let { clips(it) }
            }
            SessionState.Error -> NightPanel { Text(stringResource(R.string.session_error_guidance), color = MaterialTheme.colorScheme.error) }
            else -> {
                if (state == SessionState.Ready) {
                    RecordingPreparation(savedCalibration, clipChoice, onStart)
                } else {
                    RecordingControls(state, monitor, onStop)
                    RecordingLevelPanel(monitor)
                }
                if (notificationAccess != null && notificationAccess != PermissionAccess.Granted) {
                    PermissionPrompt(notificationAccess, stringResource(R.string.permission_notification_explanation),
                        stringResource(R.string.permission_notification_request),
                        stringResource(R.string.permission_notification_retry), onNotificationPermission, R.drawable.ic_bell)
                }
                if (state != SessionState.Ready) {
                    NightPanel {
                        NightLabel(stringResource(R.string.recording_sound_warning), R.drawable.ic_shield, MaterialTheme.colorScheme.secondary)
                        Text(stringResource(R.string.recording_background_notice), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingPreparation(
    calibration: Calibration?,
    clipChoice: ClipChoice,
    onStart: (() -> Unit)?,
) {
    NightPanel {
        Text(stringResource(R.string.recording_position_hint), style = MaterialTheme.typography.titleLarge)
        NightButton(stringResource(R.string.recording_start), { onStart?.invoke() }, R.drawable.ic_microphone,
            enabled = onStart != null)
        Text(stringResource(R.string.session_notice), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    NightPanel {
        if (calibration != null) {
            NightLabel(stringResource(R.string.session_calibration_available), R.drawable.ic_check,
                MaterialTheme.colorScheme.tertiary)
            Text(stringResource(R.string.environment_thresholds, calibration.entryDbfs, calibration.exitDbfs),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(stringResource(R.string.session_calibration_required), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(stringResource(when {
            clipChoice.busy -> R.string.recording_clip_loading
            clipChoice.enabled == true -> R.string.clip_setting_on
            clipChoice.enabled == false -> R.string.clip_setting_off
            else -> R.string.recording_clip_choose
        }), style = MaterialTheme.typography.bodyMedium)
    }
    Text(stringResource(R.string.media_warning_hint), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}
