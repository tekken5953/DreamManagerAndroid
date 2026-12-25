package app.yourdreamandroid.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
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

@Composable
internal fun SessionScreen(
    onStart: () -> Unit,
    onEnvironment: () -> Unit,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
    savedCalibration: Calibration? = null,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        NightHeading(stringResource(R.string.session_ready))
        NightPanel {
            Text(stringResource(if (savedCalibration == null) R.string.session_calibration_required else R.string.session_notice))
            if (savedCalibration != null) {
                Text(stringResource(R.string.environment_calibration_saved), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.environment_thresholds, savedCalibration.entryDbfs, savedCalibration.exitDbfs))
            }
        }
        OutlinedButton(
            onClick = onEnvironment,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.environment_title))
        }
        Button(
            onClick = onStart,
            enabled = savedCalibration != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.session_start))
        }
        OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.history_title))
        }
    }
}

@Composable
internal fun MicrophonePermissionScreen(
    access: PermissionAccess,
    onRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        NightHeading(stringResource(R.string.permission_microphone_title))
        PermissionPrompt(
            access, stringResource(R.string.permission_microphone_explanation),
            stringResource(R.string.permission_microphone_request),
            stringResource(R.string.permission_microphone_retry), onRequest,
        )
    }
}

@Composable
internal fun PermissionPrompt(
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
