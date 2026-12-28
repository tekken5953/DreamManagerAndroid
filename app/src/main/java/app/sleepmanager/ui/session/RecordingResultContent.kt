package app.sleepmanager.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.data.RecordingStatus
import app.sleepmanager.domain.session.EventStatistics
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightPanel

@Composable
internal fun ResultContent(result: RecordLoad<SessionResult?>, historyDetail: Boolean = false) {
    NightPanel {
        when (result) {
            RecordLoad.Loading -> Text(stringResource(R.string.history_loading))
            RecordLoad.Failed -> Text(stringResource(R.string.history_error), color = MaterialTheme.colorScheme.error)
            is RecordLoad.Loaded -> {
                val value = result.value
                if (value == null) {
                    Text(stringResource(R.string.history_empty))
                } else if (historyDetail) {
                    HistoryResultSummary(value)
                } else {
                    Text(recordingDate(value.session.startedAtMs), style = MaterialTheme.typography.titleMedium)
                    NightLabel(recordingStatus(value.session.status),
                        if (value.session.status == RecordingStatus.COMPLETED) R.drawable.ic_check else R.drawable.ic_wave, statusColor(value.session.status))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(stringResource(R.string.statistics_valid, duration(value.statistics.validMs)), style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary)
                    DetailedStatistics(value)
                }
            }
        }
    }
}

@Composable
private fun HistoryResultSummary(value: SessionResult) {
    var expanded by rememberSaveable(value.session.id) { mutableStateOf(false) }
    val stats = value.statistics
    val colors = MaterialTheme.colorScheme
    Text(recordingDate(value.session.startedAtMs), style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant)
    NightLabel(recordingStatus(value.session.status),
        if (value.session.status == RecordingStatus.COMPLETED) R.drawable.ic_check else R.drawable.ic_wave,
        statusColor(value.session.status))
    Text(stringResource(R.string.statistics_valid_label), style = MaterialTheme.typography.bodyMedium)
    Text(duration(stats.validMs), style = MaterialTheme.typography.headlineMedium, color = colors.primary)
    HorizontalDivider(color = colors.outlineVariant)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val snoring = stringResource(R.string.statistics_count, stats.snoringCount)
        val speech = stats.sleepTalking?.let { stringResource(R.string.statistics_speech_count, it.count) }
            ?: stringResource(R.string.statistics_speech_missing)
        if (maxWidth >= 220.dp * LocalDensity.current.fontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(snoring, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.tertiary)
                Text(speech, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.secondary)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(snoring, style = MaterialTheme.typography.titleMedium, color = colors.tertiary)
                Text(speech, style = MaterialTheme.typography.titleMedium, color = colors.secondary)
            }
        }
    }
    DetectionNotices(value)
    if (value.session.missedClips > 0) {
        Text(stringResource(R.string.clip_missed, value.session.missedClips), color = colors.error)
    }
    TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (expanded) R.string.statistics_details_hide else R.string.statistics_details_show))
        Icon(painterResource(R.drawable.ic_arrow_right), contentDescription = null,
            modifier = Modifier.rotate(if (expanded) -90f else 90f))
    }
    if (expanded) {
        HorizontalDivider(color = colors.outlineVariant)
        DetailedStatistics(value, historyDetail = true)
    }
}

@Composable
private fun DetailedStatistics(value: SessionResult, historyDetail: Boolean = false) {
    val stats = value.statistics
    val unavailable = stringResource(R.string.statistics_unavailable)
    Text(stringResource(R.string.statistics_elapsed, duration(value.session.elapsedMs)), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(stringResource(R.string.statistics_gaps, value.gapMs / 1000.0), color = MaterialTheme.colorScheme.onSurfaceVariant)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    DetectionSummary(value, historyDetail)
    if (!historyDetail && value.session.missedClips > 0) {
        Text(stringResource(R.string.clip_missed, value.session.missedClips), color = MaterialTheme.colorScheme.error)
    }
    Text(stringResource(R.string.statistics_unclassified, value.unclassifiedCount), color = MaterialTheme.colorScheme.onSurfaceVariant)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text(stringResource(R.string.statistics_snoring_interval), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.statistics_interval,
        stats.averageIntervalMs?.let { stringResource(R.string.statistics_seconds, it / 1000.0) } ?: unavailable))
    if (stats.intervalCount > 0) Text(stringResource(R.string.statistics_interval_samples, stats.intervalCount))
    Text(stringResource(R.string.statistics_interval_notice), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DetectionSummary(result: SessionResult, historyDetail: Boolean = false) {
    val stats = result.statistics
    val speech = stats.sleepTalking
    val snoring = EventStatistics(stats.snoringCount, stats.snoringMs, stats.hourlyCount)
    val snoringTitle = if (historyDetail) stringResource(R.string.clip_type_snoring)
        else stringResource(R.string.statistics_count, snoring.count)
    if (speech == null) {
        DetectionMetrics(snoringTitle, snoring, MaterialTheme.colorScheme.tertiary)
        if (!historyDetail) Text(stringResource(R.string.statistics_speech_missing), color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        val speechTitle = if (historyDetail) stringResource(R.string.clip_type_speech)
            else stringResource(R.string.statistics_speech_count, speech.count)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 320.dp * LocalDensity.current.fontScale) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetectionMetrics(snoringTitle, snoring, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    DetectionMetrics(speechTitle, speech, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetectionMetrics(snoringTitle, snoring, MaterialTheme.colorScheme.tertiary)
                    DetectionMetrics(speechTitle, speech, MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
    result.hourlyNotice?.let { reason ->
        Text(stringResource(R.string.statistics_hourly, stringResource(reason)))
    }
    if (!historyDetail) DetectionNotices(result)
}

@Composable
private fun DetectionNotices(result: SessionResult) {
    if (result.statistics.sleepTalking != null) {
        Text(stringResource(R.string.statistics_speech_notice), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (result.showPlaybackWarning) {
            Text(stringResource(R.string.statistics_playback_warning), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun DetectionMetrics(title: String, metrics: EventStatistics, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = color)
        Text(stringResource(R.string.statistics_duration, metrics.durationMs / 1000.0))
        metrics.hourlyCount?.let {
            Text(stringResource(R.string.statistics_hourly, stringResource(R.string.statistics_number, it)))
        }
    }
}
