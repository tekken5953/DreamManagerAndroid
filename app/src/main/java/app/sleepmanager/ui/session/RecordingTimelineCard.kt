package app.sleepmanager.ui.session

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.domain.session.FirstDetection
import app.sleepmanager.domain.session.RecordingTimeline
import app.sleepmanager.ui.theme.NightPanel
import app.sleepmanager.ui.theme.SleepManagerTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class TimelineKind(@get:StringRes val label: Int) {
    SNORING(R.string.clip_type_snoring),
    SPEECH(R.string.clip_type_speech),
}

@Composable
internal fun RecordingTimelineCard(timeline: RecordingTimeline) {
    NightPanel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_clock), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.tertiary)
            Text(stringResource(R.string.timeline_title), style = MaterialTheme.typography.titleMedium)
        }
        val rows = listOf(
            TimelineKind.SNORING to timeline.firstSnoring,
            TimelineKind.SPEECH to timeline.firstSpeech,
        ).sortedBy { (_, value) -> (value as? FirstDetection.Detected)?.elapsedMs ?: Long.MAX_VALUE }
        rows.forEach { (kind, value) -> TimelineEntry(kind, value, timeline.recordingStartedAtMs) }
    }
}

@Composable
private fun TimelineEntry(kind: TimelineKind, value: FirstDetection, recordingStartedAtMs: Long) {
    val colors = MaterialTheme.colorScheme
    val dotColor = when (kind) {
        TimelineKind.SNORING -> colors.tertiary
        TimelineKind.SPEECH -> colors.secondary
    }
    val valueText = when (value) {
        is FirstDetection.Detected -> if (value.elapsedMs < 1000) {
            stringResource(R.string.timeline_immediate)
        } else {
            stringResource(R.string.timeline_elapsed_after, historyDuration(value.elapsedMs))
        }
        FirstDetection.NotDetected -> stringResource(R.string.timeline_not_detected)
        FirstDetection.AnalysisDisabled -> stringResource(R.string.timeline_analysis_disabled)
        FirstDetection.NoRecord -> stringResource(R.string.timeline_no_record)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(8.dp).background(dotColor, CircleShape))
        Text(
            stringResource(kind.label),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                valueText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (value is FirstDetection.Detected) FontWeight.Bold else FontWeight.Normal,
                color = if (value is FirstDetection.Detected) colors.onSurface else colors.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
            if (value is FirstDetection.Detected) {
                Text(
                    detectionClock(recordingStartedAtMs, value.atMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun detectionClock(startedAtMs: Long, atMs: Long): String {
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(startedAtMs).atZone(zone).toLocalDate()
    val detected = Instant.ofEpochMilli(atMs).atZone(zone)
    val clock = detected.format(DateTimeFormatter.ofPattern("HH:mm"))
    return when (detected.toLocalDate()) {
        start -> clock
        start.plusDays(1) -> stringResource(R.string.timeline_next_day, clock)
        else -> detected.format(DateTimeFormatter.ofPattern("M/d HH:mm"))
    }
}

@Preview(name = "감지 기록", locale = "ko", widthDp = 360)
@Composable
private fun TimelineDetectedPreview() {
    val start = previewStart()
    TimelinePreview(RecordingTimeline(start, previewDetection(start, 42 * 60_000L),
        previewDetection(start, 135 * 60_000L)))
}

@Preview(name = "미감지", locale = "ko", widthDp = 360)
@Composable
private fun TimelineNotDetectedPreview() {
    TimelinePreview(RecordingTimeline(previewStart(), FirstDetection.NotDetected, FirstDetection.NotDetected))
}

@Preview(name = "음성 분석 꺼짐", locale = "ko", widthDp = 360)
@Composable
private fun TimelineDisabledPreview() {
    val start = previewStart()
    TimelinePreview(RecordingTimeline(start, previewDetection(start, 42_000), FirstDetection.AnalysisDisabled))
}

@Preview(name = "이전 기록 · 큰 글씨", locale = "ko", widthDp = 320, fontScale = 1.8f)
@Composable
private fun TimelineLegacyPreview() {
    TimelinePreview(RecordingTimeline(previewStart(), FirstDetection.NotDetected, FirstDetection.NoRecord))
}

private fun previewStart() = LocalDate.of(2026, 12, 29).atTime(23, 0)
    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun previewDetection(start: Long, elapsed: Long) = FirstDetection.Detected(start + elapsed, elapsed)

@Composable
private fun TimelinePreview(timeline: RecordingTimeline) {
    SleepManagerTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp)) {
                RecordingTimelineCard(timeline)
            }
        }
    }
}
