package app.sleepmanager.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.data.RecordingStatus
import app.sleepmanager.domain.session.EventStatistics
import app.sleepmanager.ui.theme.NightLabel
import app.sleepmanager.ui.theme.NightDialog
import app.sleepmanager.ui.theme.NightPanel

@Composable
internal fun ResultContent(
    result: RecordLoad<SessionResult?>,
    historyDetail: Boolean = false,
    clips: @Composable (SessionResult) -> Unit = {},
) {
    val value = (result as? RecordLoad.Loaded)?.value
    var expanded by rememberSaveable(value?.session?.id) { mutableStateOf(false) }
    var snoringExpanded by rememberSaveable(value?.session?.id) { mutableStateOf(false) }
    var speechExpanded by rememberSaveable(value?.session?.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(if (historyDetail) 12.dp else 16.dp)) {
        NightPanel {
            when (result) {
                RecordLoad.Loading -> Text(stringResource(R.string.history_loading))
                RecordLoad.Failed -> Text(stringResource(R.string.history_error), color = MaterialTheme.colorScheme.error)
                is RecordLoad.Loaded -> {
                    val value = result.value
                    if (value == null) {
                        Text(stringResource(R.string.history_empty))
                    } else {
                        ResultHeader(value, historyDetail)
                        ResultSummary(value, expanded) { expanded = !expanded }
                    }
                }
            }
        }
        value?.let {
            if (expanded) {
                DetailedStatistics(it, snoringExpanded, speechExpanded, { snoringExpanded = !snoringExpanded }, { speechExpanded = !speechExpanded })
                RecordingTimelineCard(it.timeline)
                HourlySnoringCard(it.statistics.snoringByHour)
            }
            clips(it)
        }
    }
}

@Composable
private fun ResultHeader(value: SessionResult, historyDetail: Boolean) {
    val typography = MaterialTheme.typography
    Text(recordingDate(value.session.startedAtMs),
        style = if (historyDetail) typography.bodyMedium else typography.titleMedium,
        color = if (historyDetail) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
    NightLabel(recordingStatus(value.session.status),
        if (value.session.status == RecordingStatus.COMPLETED) R.drawable.ic_check else R.drawable.ic_wave,
        statusColor(value.session.status))
}

@Composable
private fun ResultSummary(value: SessionResult, expanded: Boolean, onToggle: () -> Unit) {
    val stats = value.statistics
    val colors = MaterialTheme.colorScheme
    val elapsed = value.session.elapsedMs.takeIf { it > 0 } ?: stats.validMs
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.statistics_elapsed_label), style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant)
            Text(duration(elapsed), style = MaterialTheme.typography.headlineMedium)
            if (elapsed != stats.validMs) {
                Text(stringResource(R.string.statistics_valid, duration(stats.validMs)),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        Icon(painterResource(R.drawable.ic_night), null, Modifier.size(36.dp)
            .background(colors.surfaceVariant, CircleShape).padding(8.dp), tint = colors.tertiary)
    }
    HorizontalDivider(color = colors.outlineVariant)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val speech = stats.sleepTalking
        val snoringTile: @Composable (Modifier) -> Unit = {
            MetricTile(stringResource(R.string.clip_filter_snoring), percent(stats.snoring), it, colors.tertiary,
                stringResource(R.string.statistics_integer_count, stats.snoringCount),
                stringResource(R.string.statistics_count, stats.snoringCount))
        }
        val speechTile: @Composable (Modifier) -> Unit = {
            MetricTile(stringResource(R.string.clip_filter_speech),
                speech?.let { percent(it) } ?: stringResource(
                    if (value.session.speechAnalysisEnabled == false) R.string.statistics_analysis_disabled else R.string.timeline_no_record),
                it, colors.secondary, speech?.let { stringResource(R.string.statistics_integer_count, it.count) },
                speech?.let { stringResource(R.string.statistics_speech_count, it.count) })
        }
        val noiseTile: @Composable (Modifier) -> Unit = {
            MetricTile(stringResource(R.string.clip_type_unknown),
                stringResource(R.string.statistics_integer_count, value.unclassifiedCount), it, NoiseAccent)
        }
        if (maxWidth >= 260.dp * LocalDensity.current.fontScale) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                snoringTile(Modifier.weight(1f).fillMaxHeight())
                speechTile(Modifier.weight(1f).fillMaxHeight())
                noiseTile(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                snoringTile(Modifier.fillMaxWidth())
                speechTile(Modifier.fillMaxWidth())
                noiseTile(Modifier.fillMaxWidth())
            }
        }
    }
    DetectionNotices(value)
    MissedClipsNotice(value)
    TextButton(onClick = onToggle, modifier = Modifier.fillMaxWidth()
        .background(colors.surfaceVariant, MaterialTheme.shapes.small)) {
        Text(stringResource(if (expanded) R.string.statistics_details_hide else R.string.statistics_details_show))
        ExpandChevron(expanded)
    }
}

private val NoiseAccent = Color(0xFFFFD1AA)

@Composable
private fun DetailedStatistics(value: SessionResult, snoringExpanded: Boolean, speechExpanded: Boolean,
                               toggleSnoring: () -> Unit, toggleSpeech: () -> Unit) {
    val stats = value.statistics
    if (value.gapMs > 0) {
        NightPanel {
            Text(stringResource(R.string.statistics_gaps, value.gapMs / 1000.0), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    DetectionCard(R.string.clip_type_snoring, R.drawable.ic_wave, stats.snoring,
        MaterialTheme.colorScheme.tertiary, snoringExpanded, toggleSnoring, value.hourlyNotice)
    stats.sleepTalking?.let {
        DetectionCard(R.string.clip_type_speech, R.drawable.ic_microphone, it,
            MaterialTheme.colorScheme.secondary, speechExpanded, toggleSpeech, value.hourlyNotice)
    }
    NightPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_wave), null, Modifier.size(24.dp), tint = NoiseAccent)
            Text(stringResource(R.string.clip_type_unknown), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.statistics_integer_count, value.unclassifiedCount),
                Modifier.background(NoiseAccent.copy(alpha = 0.15f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
                color = NoiseAccent)
        }
    }
}

@Composable
private fun ExpandChevron(expanded: Boolean) {
    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null,
        modifier = Modifier.size(20.dp).rotate(if (expanded) -90f else 90f),
        tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun percent(metrics: EventStatistics): String =
    metrics.durationPercent?.let { stringResource(R.string.statistics_percent, it) }
        ?: stringResource(R.string.statistics_unavailable)

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier,
                       color: Color = MaterialTheme.colorScheme.onSurface, count: String? = null,
                       countDescription: String? = null) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
        .padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
        if (count != null) Text(count, Modifier.clearAndSetSemantics { contentDescription = countDescription ?: count },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable
private fun DetectionPair(
    minWidth: Dp,
    verticalSpacing: Dp,
    snoring: @Composable (Modifier) -> Unit,
    speech: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= minWidth * LocalDensity.current.fontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                snoring(Modifier.weight(1f))
                speech(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(verticalSpacing)) {
                snoring(Modifier)
                speech(Modifier)
            }
        }
    }
}

@Composable
private fun MissedClipsNotice(value: SessionResult) {
    if (value.session.missedClips > 0) {
        Text(stringResource(R.string.clip_missed, value.session.missedClips), color = MaterialTheme.colorScheme.error)
    }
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
private fun DetectionCard(title: Int, icon: Int, metrics: EventStatistics, color: Color,
                          expanded: Boolean, onToggle: () -> Unit, hourlyNotice: Int?) {
    val unavailable = stringResource(R.string.statistics_unavailable)
    val ratio = percent(metrics)
    val state = stringResource(if (expanded) R.string.statistics_section_expanded else R.string.statistics_section_collapsed)
    NightPanel {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = state }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.background(color.copy(alpha = 0.15f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(icon), null, Modifier.size(16.dp), tint = color)
                    Text(stringResource(title), style = MaterialTheme.typography.labelMedium, color = color)
                }
            }
            Text(ratio, style = MaterialTheme.typography.titleLarge, color = color)
            ExpandChevron(expanded)
        }
        if (expanded) {
            Text(stringResource(R.string.statistics_ratio_label), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            metrics.durationPercent?.let {
                Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
                    Box(Modifier.fillMaxWidth((it / 100).toFloat().coerceIn(0f, 1f)).height(8.dp).background(color, CircleShape))
                }
            }
            DetectionPair(220.dp, 8.dp,
                snoring = { MetricTile(stringResource(R.string.statistics_duration_label), statisticDuration(metrics.durationMs), it) },
                speech = { MetricTile(stringResource(R.string.statistics_hourly_label),
                    metrics.hourlyCount?.let { stringResource(R.string.statistics_number, it) }
                        ?: hourlyNotice?.let { stringResource(it) } ?: unavailable, it) })
            DetectionPair(220.dp, 8.dp,
                snoring = { MetricTile(stringResource(R.string.statistics_average_label),
                    metrics.averageDurationMs?.let { stringResource(R.string.statistics_precise_seconds, it / 1000.0) } ?: unavailable, it) },
                speech = { MetricTile(stringResource(R.string.statistics_longest_label),
                    metrics.longestDurationMs?.let { statisticDuration(it) } ?: unavailable, it) })
            IntervalMetric(metrics.averageIntervalMs?.let { statisticDuration(it.toLong()) } ?: unavailable)
        }
    }
}

@Composable
private fun IntervalMetric(value: String) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
        .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.statistics_interval_label), Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(onClick = { showInfo = true }, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_info),
                    contentDescription = stringResource(R.string.statistics_interval_info),
                    modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
    if (showInfo) {
        NightDialog(
            title = stringResource(R.string.statistics_interval_label),
            icon = R.drawable.ic_info,
            onDismissRequest = { showInfo = false },
            confirmLabel = stringResource(R.string.session_confirm),
            onConfirm = { showInfo = false },
        ) {
            Text(stringResource(R.string.statistics_interval_notice))
        }
    }
}

@Composable
private fun statisticDuration(ms: Long): String = when {
    ms >= 3_600_000 -> duration(ms)
    ms >= 60_000 -> stringResource(R.string.statistics_minutes_seconds, ms / 60_000, ms / 1000 % 60)
    else -> stringResource(R.string.statistics_seconds, ms / 1000.0)
}
