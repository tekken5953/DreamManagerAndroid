package app.sleepmanager.ui.session

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sleepmanager.R
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.session.RecordingMonitor
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.ui.theme.NightHeading
import app.sleepmanager.ui.theme.NightButton
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightPanel
import app.sleepmanager.ui.theme.NightScrollContent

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
    deleteStatus: DeleteStatus = DeleteStatus.Idle,
    onDelete: (String) -> Unit = {},
) {
    val result = (completedResult as? RecordLoad.Loaded)?.value
    val resultId = result?.session?.id
    var confirmDelete by rememberSaveable(resultId) { mutableStateOf(false) }
    if (state == SessionState.Completed && confirmDelete && resultId != null) {
        DeleteRecordDialog(onConfirm = { confirmDelete = false; onDelete(resultId) }, onDismiss = { confirmDelete = false })
    }
    val title = when (state) {
        SessionState.Ready, SessionState.Recording, SessionState.Paused, SessionState.Stopping -> R.string.session_ready
        SessionState.Completed -> R.string.session_result
        SessionState.Error -> R.string.session_error
    }
    Column(modifier.fillMaxSize()) {
        NightHeading(stringResource(title), when (state) {
            SessionState.Completed -> R.drawable.ic_check
            SessionState.Recording, SessionState.Paused, SessionState.Stopping -> R.drawable.ic_wave
            else -> R.drawable.ic_microphone
        }, onBack = onClose.takeIf { state.canStart }, backEnabled = deleteStatus != DeleteStatus.Deleting,
            trailing = if (state == SessionState.Completed) {
                { HistoryDeleteButton(resultId != null && deleteStatus != DeleteStatus.Deleting) { confirmDelete = true } }
            } else null)
        key(state == SessionState.Ready, state == SessionState.Completed) {
            NightScrollContent(spacing = 16.dp, horizontalPadding = if (state == SessionState.Ready) 16.dp else 20.dp) {
                when (state) {
                    SessionState.Completed -> {
                        if (deleteStatus == DeleteStatus.Failed) {
                            Text(stringResource(R.string.history_delete_error), color = MaterialTheme.colorScheme.error)
                        }
                        ResultContent(completedResult, clips = { if (deleteStatus != DeleteStatus.Deleting) clips(it) })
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
    }
}

private val preparationCard = Color(0xFF21273F)
private val preparationTile = Color(0xFF2A304B)
private val preparationOutline = Color(0xFF383F5C)
private val preparationText = Color(0xFFF1F5F9)
private val preparationMuted = Color(0xFFA8B3CF)

@Composable
private fun RecordingPreparation(
    calibration: Calibration?,
    clipChoice: ClipChoice,
    onStart: (() -> Unit)?,
) {
    PreparationPanel(spacing = 16.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Surface(Modifier.size(40.dp), shape = RoundedCornerShape(12.dp), color = preparationTile) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_phone), contentDescription = null, modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.recording_position_hint), style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp, lineHeight = 28.sp))
                Text(stringResource(R.string.session_notice), style = MaterialTheme.typography.bodySmall, color = preparationMuted)
            }
        }
        NightButton(stringResource(R.string.recording_start), { onStart?.invoke() }, R.drawable.ic_microphone,
            enabled = onStart != null)
    }
    PreparationPanel(spacing = 12.dp) {
        if (calibration != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, modifier = Modifier.size(20.dp),
                    tint = Color(0xFF57F1DB))
                Text(stringResource(R.string.session_calibration_available), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThresholdTile(stringResource(R.string.recording_entry_threshold), calibration.entryDbfs, Modifier.weight(1f))
                ThresholdTile(stringResource(R.string.recording_exit_threshold), calibration.exitDbfs, Modifier.weight(1f))
            }
        } else {
            Text(stringResource(R.string.session_calibration_required), color = preparationMuted)
        }
        HorizontalDivider(color = preparationOutline.copy(alpha = 0.7f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_wave), contentDescription = null, modifier = Modifier.size(18.dp), tint = preparationMuted)
            Text(stringResource(R.string.recording_clip_status_label), Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp))
            Surface(shape = CircleShape, color = preparationTile) {
                Text(stringResource(when {
                    clipChoice.busy -> R.string.recording_clip_status_loading
                    clipChoice.enabled == true -> R.string.recording_clip_status_on
                    clipChoice.enabled == false -> R.string.recording_clip_status_off
                    else -> R.string.recording_clip_status_choose
                }), Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall, color = preparationMuted)
            }
        }
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = preparationCard.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, preparationOutline.copy(alpha = 0.7f))) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Icon(painterResource(R.drawable.ic_info), contentDescription = null, modifier = Modifier.size(18.dp), tint = preparationMuted)
            Text(stringResource(R.string.media_warning_hint), Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall, color = preparationMuted)
        }
    }
}

@Composable
private fun PreparationPanel(spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = preparationCard.copy(alpha = 0.9f),
        contentColor = preparationText, border = BorderStroke(1.dp, preparationOutline)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

@Composable
private fun ThresholdTile(label: String, value: Double, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = preparationTile.copy(alpha = 0.8f), contentColor = preparationText) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = preparationMuted)
            Text(stringResource(R.string.recording_level, value), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp))
        }
    }
}
