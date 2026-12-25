package app.yourdreamandroid.ui.session

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.R
import app.yourdreamandroid.domain.session.RecordingMonitor
import app.yourdreamandroid.domain.session.SessionState
import app.yourdreamandroid.domain.calibration.SplReference
import app.yourdreamandroid.ui.theme.NightHeading
import app.yourdreamandroid.ui.theme.NightPanel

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
    splReference: SplReference? = null,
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
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        NightHeading(stringResource(title))
        when (state) {
            SessionState.Completed -> ResultContent(completedResult)
            SessionState.Error -> NightPanel { Text(stringResource(R.string.session_error_guidance)) }
            else -> {
                NightPanel {
                    Text(stringResource(R.string.recording_graph_title), style = MaterialTheme.typography.titleMedium)
                    val latest = monitor.levels.lastOrNull()
                    if (latest == null) {
                        Text(stringResource(R.string.recording_graph_waiting), style = MaterialTheme.typography.headlineSmall)
                    } else {
                        val primary = stringResource(R.string.recording_level, latest)
                        val estimated = splReference?.estimate(latest)
                        val secondary = when {
                            splReference == null -> stringResource(R.string.recording_spl_required)
                            estimated == null -> stringResource(R.string.recording_spl_unavailable)
                            else -> stringResource(R.string.recording_spl_estimated, estimated)
                        }
                        val secondaryStyle = SpanStyle(fontSize = MaterialTheme.typography.bodySmall.fontSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(buildAnnotatedString {
                            append(primary)
                            append("  ")
                            withStyle(secondaryStyle) { append(secondary) }
                        }, style = MaterialTheme.typography.headlineSmall)
                    }
                    DecibelGraph(monitor.levels)
                    Text(stringResource(R.string.recording_graph_window), style = MaterialTheme.typography.bodySmall)
                }
                NightPanel {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.recording_elapsed))
                        val seconds = monitor.elapsedMs / 1000
                        Text(stringResource(R.string.recording_timer, seconds / 3600, seconds / 60 % 60, seconds % 60),
                            style = MaterialTheme.typography.displaySmall)
                        Button(onClick = onStop, enabled = state == SessionState.Recording,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Text(stringResource(if (state == SessionState.Stopping) R.string.session_stopping else R.string.session_stop))
                        }
                    }
                }
                if (notificationAccess != null && notificationAccess != PermissionAccess.Granted) {
                    PermissionPrompt(notificationAccess, stringResource(R.string.permission_notification_explanation),
                        stringResource(R.string.permission_notification_request),
                        stringResource(R.string.permission_notification_retry), onNotificationPermission)
                }
                NightPanel {
                    Text(stringResource(R.string.recording_sound_warning))
                    Text(stringResource(R.string.recording_background_notice), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (state.canStart) {
            OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.recording_home))
            }
        }
    }
}

@Composable
private fun DecibelGraph(levels: List<Double>) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    val description = stringResource(R.string.recording_graph_description)
    Row(Modifier.fillMaxWidth().height(144.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Text("0", style = MaterialTheme.typography.labelSmall)
            Text("−60", style = MaterialTheme.typography.labelSmall)
            Text("−120", style = MaterialTheme.typography.labelSmall)
        }
        Canvas(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = description }) {
            for (fraction in listOf(0f, 0.5f, 1f)) {
                val y = size.height * fraction
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            val step = size.width / (RecordingMonitor.HISTORY_SIZE - 1)
            val start = RecordingMonitor.HISTORY_SIZE - levels.size
            val path = Path()
            levels.forEachIndexed { index, level ->
                val x = (start + index) * step
                val y = (-level.coerceIn(-120.0, 0.0) / 120.0).toFloat() * size.height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                if (index == levels.lastIndex) drawCircle(line, 2.dp.toPx(), Offset(x, y))
            }
            drawPath(path, line, style = Stroke(width = 2.dp.toPx()))
        }
    }
}
