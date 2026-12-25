package app.yourdreamandroid.ui.session

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.R
import app.yourdreamandroid.data.RecordingSession
import app.yourdreamandroid.ui.theme.NightOutlinedButton
import app.yourdreamandroid.ui.theme.NightPanel

@Composable
internal fun DeleteRecordDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text(stringResource(R.string.history_delete)) },
        text = { Text(stringResource(R.string.history_delete_confirm)) },
        confirmButton = {
            TextButton(onClick = { onConfirm() }) {
                Text(stringResource(R.string.history_delete_action), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss() }) { Text(stringResource(R.string.history_cancel)) }
        },
    )
}

@Composable
internal fun HistoryDetailContent(
    detail: RecordLoad<SessionResult?>,
    selectedId: String,
    deleteStatus: DeleteStatus,
    onConfirmDelete: () -> Unit,
) {
    val session = (detail as? RecordLoad.Loaded)?.value?.session
    ResultContent(if (session != null && session.id != selectedId) RecordLoad.Loading else detail)
    if (session?.id == selectedId) {
        NightOutlinedButton(stringResource(R.string.history_delete), onConfirmDelete, R.drawable.ic_trash,
            enabled = deleteStatus != DeleteStatus.Deleting, destructive = true,
            modifier = Modifier.padding(top = 12.dp))
        if (deleteStatus == DeleteStatus.Failed) Text(stringResource(R.string.history_delete_error), color = MaterialTheme.colorScheme.error)
    }
}

internal fun LazyListScope.historyItems(history: RecordLoad<List<RecordingSession>>, onSelect: (String) -> Unit) {
    when (history) {
        RecordLoad.Loading -> item { Text(stringResource(R.string.history_loading)) }
        RecordLoad.Failed -> item { NightPanel { Text(stringResource(R.string.history_error), color = MaterialTheme.colorScheme.error) } }
        is RecordLoad.Loaded -> {
            if (history.value.isEmpty()) item {
                NightPanel {
                    Icon(painterResource(R.drawable.ic_history), contentDescription = null,
                        modifier = Modifier.align(Alignment.CenterHorizontally).size(44.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text(stringResource(R.string.history_empty), modifier = Modifier.align(Alignment.CenterHorizontally),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(history.value, key = { it.id }) { session ->
                OutlinedButton(onClick = { onSelect(session.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 94.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                            Icon(painterResource(R.drawable.ic_night), null, Modifier.padding(10.dp).size(22.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(recordingDate(session.startedAtMs), style = MaterialTheme.typography.titleMedium)
                            Text(recordingStatus(session.status), color = statusColor(session.status), style = MaterialTheme.typography.labelMedium)
                            Text(stringResource(R.string.statistics_valid, duration(session.validMs)),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(painterResource(R.drawable.ic_arrow_right), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
