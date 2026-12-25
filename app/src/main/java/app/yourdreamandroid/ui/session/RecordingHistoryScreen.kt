package app.yourdreamandroid.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.R
import app.yourdreamandroid.data.RecordingSession
import app.yourdreamandroid.ui.theme.NightHeading
import app.yourdreamandroid.ui.theme.NightPanel
import java.text.DateFormat
import java.util.Date

@Composable
internal fun RecordingHistoryScreen(
    history: RecordLoad<List<RecordingSession>>,
    selectedId: String?,
    detail: RecordLoad<SessionResult?>,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    deleteStatus: DeleteStatus = DeleteStatus.Idle,
    onDelete: (String) -> Unit = {},
) {
    var confirmDelete by rememberSaveable(selectedId) { mutableStateOf(false) }
    if (confirmDelete && selectedId != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.history_delete)) },
            text = { Text(stringResource(R.string.history_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(selectedId) }) {
                    Text(stringResource(R.string.history_delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.history_cancel)) }
            },
        )
    }
    LazyColumn(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            NightHeading(stringResource(if (selectedId == null) R.string.history_title else R.string.history_detail))
            OutlinedButton(onClick = onBack, enabled = deleteStatus != DeleteStatus.Deleting, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.history_back))
            }
        }
        if (selectedId != null) {
            item {
                val session = (detail as? RecordLoad.Loaded)?.value?.session
                ResultContent(if (session != null && session.id != selectedId) RecordLoad.Loading else detail)
                if (session?.id == selectedId) {
                    OutlinedButton(onClick = { confirmDelete = true }, enabled = deleteStatus != DeleteStatus.Deleting,
                        modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.history_delete)) }
                    if (deleteStatus == DeleteStatus.Failed) Text(stringResource(R.string.history_delete_error))
                }
            }
        } else when (history) {
            RecordLoad.Loading -> item { Text(stringResource(R.string.history_loading)) }
            RecordLoad.Failed -> item { Text(stringResource(R.string.history_error)) }
            is RecordLoad.Loaded -> {
                if (history.value.isEmpty()) item { Text(stringResource(R.string.history_empty)) }
                items(history.value, key = { it.id }) { session ->
                    OutlinedButton(onClick = { onSelect(session.id) }, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(recordingDate(session.startedAtMs))
                            Text(recordingStatus(session.status))
                            Text(stringResource(R.string.statistics_valid, duration(session.validMs)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ResultContent(result: RecordLoad<SessionResult?>) {
    NightPanel {
        when (result) {
            RecordLoad.Loading -> Text(stringResource(R.string.history_loading))
            RecordLoad.Failed -> Text(stringResource(R.string.history_error))
            is RecordLoad.Loaded -> {
                val value = result.value
                if (value == null) {
                    Text(stringResource(R.string.history_empty))
                } else {
                    val stats = value.statistics
                    val unavailable = stringResource(R.string.statistics_unavailable)
                    Text(recordingDate(value.session.startedAtMs))
                    Text(recordingStatus(value.session.status))
                    Text(stringResource(R.string.statistics_valid, duration(stats.validMs)))
                    Text(stringResource(R.string.statistics_elapsed, duration(value.session.elapsedMs)))
                    Text(stringResource(R.string.statistics_gaps, value.gapMs / 1000.0))
                    Text(stringResource(R.string.statistics_count, stats.snoringCount))
                    Text(stringResource(R.string.statistics_unclassified, value.unclassifiedCount))
                    Text(stringResource(R.string.statistics_duration, stats.snoringMs / 1000.0))
                    Text(stringResource(R.string.statistics_hourly,
                        stats.hourlyCount?.let { stringResource(R.string.statistics_number, it) }
                            ?: stringResource(R.string.statistics_hourly_insufficient)))
                    Text(stringResource(R.string.statistics_interval,
                        stats.averageIntervalMs?.let { stringResource(R.string.statistics_seconds, it / 1000.0) } ?: unavailable))
                    if (stats.intervalCount > 0) Text(stringResource(R.string.statistics_interval_samples, stats.intervalCount))
                }
            }
        }
    }
}

private fun recordingDate(timestamp: Long) = DateFormat.getDateTimeInstance().format(Date(timestamp))

@Composable
private fun duration(ms: Long) = stringResource(R.string.statistics_time, ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60)

@Composable
private fun recordingStatus(status: String) = stringResource(when (status) {
    "COMPLETED" -> R.string.session_completed
    "INTERRUPTED" -> R.string.history_interrupted
    "ERROR" -> R.string.session_error
    else -> R.string.history_unknown
})
