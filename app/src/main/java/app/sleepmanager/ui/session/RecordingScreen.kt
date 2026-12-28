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
import app.sleepmanager.domain.session.RecordingMonitor
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.ui.theme.NightHeading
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
) {
    val title = when (state) {
        SessionState.Ready -> R.string.session_ready
        SessionState.Recording -> R.string.session_recording
        SessionState.Paused -> R.string.session_paused
        SessionState.Stopping -> R.string.session_stopping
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
                RecordingControls(state, monitor, onStart, onStop)
                if (state == SessionState.Ready) {
                    Text(stringResource(R.string.media_warning_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RecordingLevelPanel(state, monitor)
                if (notificationAccess != null && notificationAccess != PermissionAccess.Granted) {
                    PermissionPrompt(notificationAccess, stringResource(R.string.permission_notification_explanation),
                        stringResource(R.string.permission_notification_request),
                        stringResource(R.string.permission_notification_retry), onNotificationPermission, R.drawable.ic_bell)
                }
                NightPanel {
                    NightLabel(stringResource(R.string.recording_sound_warning), R.drawable.ic_shield, MaterialTheme.colorScheme.secondary)
                    Text(stringResource(R.string.recording_background_notice), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
