package app.sleepmanager.ui.session

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.data.RecordingSession
import app.sleepmanager.data.RecordingStatus
import app.sleepmanager.ui.theme.NightPanel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val historyClock = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN)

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
internal fun HistoryDeleteButton(enabled: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.history_delete)
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_trash), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.history_delete_action))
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
            val sessions = history.value
            val zone = ZoneId.systemDefault()
            val currentYear = LocalDate.now(zone).year
            fun start(index: Int) = Instant.ofEpochMilli(sessions[index].startedAtMs).atZone(zone)
            itemsIndexed(sessions, key = { _, session -> session.id }) { index, session ->
                val started = start(index)
                val day = started.toLocalDate()
                if (index == 0 || day != start(index - 1).toLocalDate()) {
                    val label = if (day.year == currentYear) {
                        stringResource(R.string.history_day, day.monthValue, day.dayOfMonth)
                    } else {
                        stringResource(R.string.history_day_with_year, day.year, day.monthValue, day.dayOfMonth)
                    }
                    Text(label, Modifier.padding(bottom = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HistoryCard(session, historyClock.format(started)) { onSelect(session.id) }
            }
        }
    }
}

@Composable
private fun HistoryCard(session: RecordingSession, start: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 13.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = MaterialTheme.shapes.small, color = colors.primaryContainer) {
                Icon(painterResource(R.drawable.ic_night), null, Modifier.padding(10.dp).size(16.dp),
                    tint = colors.onPrimaryContainer)
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val time = stringResource(R.string.history_start, start)
                val length = historyDuration(session.validMs)
                if (maxWidth >= 200.dp * LocalDensity.current.fontScale && session.status == RecordingStatus.COMPLETED) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(time, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        HistoryLength(length)
                    }
                } else {
                    Column {
                        Text(time, style = MaterialTheme.typography.titleSmall)
                        HistoryLength(length)
                        if (session.status != RecordingStatus.COMPLETED) {
                            Text(recordingStatus(session.status), color = statusColor(session.status),
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistoryLength(length: String) {
    Text(length, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer)
}
