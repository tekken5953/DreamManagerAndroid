package app.yourdreamandroid.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.ui.theme.NightHeading
import app.yourdreamandroid.ui.theme.NightPanel
import app.yourdreamandroid.R
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.session.SessionState

@Composable
internal fun SessionScreen(
    state: SessionState,
    microphoneAccess: PermissionAccess,
    notificationAccess: PermissionAccess?,
    onMicrophonePermission: () -> Unit,
    onNotificationPermission: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onEnvironment: () -> Unit,
    onHistory: () -> Unit,
    completedResult: RecordLoad<SessionResult?>,
    modifier: Modifier = Modifier,
    savedCalibration: Calibration? = null,
) {
    val status = when (state) {
        SessionState.Ready -> R.string.session_ready
        SessionState.Recording -> R.string.session_recording
        SessionState.Paused -> R.string.session_paused
        SessionState.Stopping -> R.string.session_stopping
        SessionState.Completed -> R.string.session_completed
        SessionState.Error -> R.string.session_error
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        NightHeading(stringResource(status))
        if (state == SessionState.Completed) ResultContent(completedResult)
        NightPanel {
            val guidance = when {
                state == SessionState.Error -> R.string.session_error_guidance
                savedCalibration == null -> R.string.session_calibration_required
                else -> R.string.session_notice
            }
            Text(stringResource(guidance))
        }
        if (savedCalibration != null) {
            Text(stringResource(R.string.environment_calibration_saved))
            Text(stringResource(R.string.environment_thresholds, savedCalibration.entryDbfs, savedCalibration.exitDbfs))
        }
        PermissionPrompt(
            access = microphoneAccess,
            explanation = stringResource(R.string.permission_microphone_explanation),
            requestLabel = stringResource(R.string.permission_microphone_request),
            retryLabel = stringResource(R.string.permission_microphone_retry),
            onRequest = onMicrophonePermission,
        )
        if (notificationAccess != null) {
            PermissionPrompt(
                access = notificationAccess,
                explanation = stringResource(R.string.permission_notification_explanation),
                requestLabel = stringResource(R.string.permission_notification_request),
                retryLabel = stringResource(R.string.permission_notification_retry),
                onRequest = onNotificationPermission,
            )
        }
        OutlinedButton(
            onClick = onEnvironment,
            enabled = state.canStart && microphoneAccess == PermissionAccess.Granted,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.environment_title))
        }
        Button(
            onClick = if (state == SessionState.Recording) onStop else onStart,
            enabled = state == SessionState.Recording ||
                (state.canStart && savedCalibration != null && microphoneAccess == PermissionAccess.Granted),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (state == SessionState.Recording) R.string.session_stop else R.string.session_start))
        }
        OutlinedButton(onClick = onHistory, enabled = state.canStart, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.history_title))
        }
    }
}

@Composable
private fun PermissionPrompt(
    access: PermissionAccess,
    explanation: String,
    requestLabel: String,
    retryLabel: String,
    onRequest: () -> Unit,
) {
    val label = when (access) {
        PermissionAccess.Request -> requestLabel
        PermissionAccess.Retry -> retryLabel
        PermissionAccess.Settings -> stringResource(R.string.permission_open_settings, requestLabel)
        PermissionAccess.Granted -> return
    }
    NightPanel {
        Text(explanation)
        OutlinedButton(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
            Text(label)
        }
    }
}
