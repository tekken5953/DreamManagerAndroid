package app.sleepmanager.ui.session

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.ui.theme.NightButton
import app.sleepmanager.ui.theme.NightOutlinedButton
import app.sleepmanager.ui.theme.NightPanel
import app.sleepmanager.ui.theme.NightHeading
import app.sleepmanager.ui.theme.NightScrollContent

@Composable
internal fun StartupPermissionScreen(
    microphoneAccess: PermissionAccess,
    notificationAccess: PermissionAccess?,
    onRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        NightHeading(stringResource(R.string.permission_title), R.drawable.ic_shield)
        NightScrollContent(spacing = 16.dp, verticalAlignment = Alignment.CenterVertically) {
            Surface(modifier = Modifier.align(Alignment.CenterHorizontally).size(104.dp),
                color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_shield), contentDescription = null, modifier = Modifier.size(52.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            NightPanel {
                Text(stringResource(R.string.permission_required), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.permission_microphone_name), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.permission_microphone_explanation))
            }
            NightPanel {
                Text(stringResource(R.string.permission_optional), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.permission_notification_name), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.permission_notification_startup_explanation))
                if (notificationAccess == null) {
                    Text(stringResource(R.string.permission_notification_legacy))
                }
            }
            val label = when (microphoneAccess) {
                PermissionAccess.Settings -> stringResource(R.string.permission_settings)
                PermissionAccess.Retry -> stringResource(R.string.permission_retry)
                else -> stringResource(R.string.permission_request)
            }
            NightButton(label, onRequest, R.drawable.ic_shield)
        }
    }
}

@Composable
internal fun PermissionPrompt(
    access: PermissionAccess,
    explanation: String,
    requestLabel: String,
    retryLabel: String,
    onRequest: () -> Unit,
    @DrawableRes icon: Int = R.drawable.ic_shield,
) {
    val label = when (access) {
        PermissionAccess.Request -> requestLabel
        PermissionAccess.Retry -> retryLabel
        PermissionAccess.Settings -> stringResource(R.string.permission_open_settings, requestLabel)
        PermissionAccess.Granted -> return
    }
    NightPanel {
        Text(explanation)
        NightOutlinedButton(label, onRequest, icon)
    }
}
