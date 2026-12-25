package app.yourdreamandroid.ui.session

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.yourdreamandroid.R
import app.yourdreamandroid.data.RecordingStatus
import app.yourdreamandroid.ui.theme.NightLabel
import app.yourdreamandroid.ui.theme.NightPanel

@Composable
internal fun ResultContent(result: RecordLoad<SessionResult?>) {
    NightPanel {
        when (result) {
            RecordLoad.Loading -> Text(stringResource(R.string.history_loading))
            RecordLoad.Failed -> Text(stringResource(R.string.history_error), color = MaterialTheme.colorScheme.error)
            is RecordLoad.Loaded -> {
                val value = result.value
                if (value == null) {
                    Text(stringResource(R.string.history_empty))
                } else {
                    val stats = value.statistics
                    val unavailable = stringResource(R.string.statistics_unavailable)
                    Text(recordingDate(value.session.startedAtMs), style = MaterialTheme.typography.titleMedium)
                    NightLabel(recordingStatus(value.session.status),
                        if (value.session.status == RecordingStatus.COMPLETED) R.drawable.ic_check else R.drawable.ic_wave, statusColor(value.session.status))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(stringResource(R.string.statistics_valid, duration(stats.validMs)), style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.statistics_elapsed, duration(value.session.elapsedMs)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.statistics_gaps, value.gapMs / 1000.0), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(stringResource(R.string.statistics_count, stats.snoringCount), style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.tertiary)
                    Text(stringResource(R.string.statistics_unclassified, value.unclassifiedCount), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
