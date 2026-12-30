package app.sleepmanager.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.domain.session.SnoringHour
import app.sleepmanager.domain.session.RecordingStatistics
import app.sleepmanager.domain.session.RecordingWindow
import app.sleepmanager.domain.session.TimeSpan
import app.sleepmanager.ui.theme.NightPanel
import app.sleepmanager.ui.theme.SleepManagerTheme
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter

private data class HourlySnoringRow(
    val hourLabel: String,
    val count: Int?,
    val dayHeading: String? = null,
    val rangeNote: String? = null,
    val partialGap: Boolean = false,
)

@Composable
internal fun HourlySnoringCard(hours: List<SnoringHour>) {
    NightPanel {
        HourlySnoringHeader(hours)
        if (hours.isEmpty()) {
            Text(stringResource(R.string.statistics_unavailable), style = MaterialTheme.typography.bodyMedium)
        } else {
            HourlySnoringRows(hourlyRows(hours))
        }
    }
}

@Composable
private fun HourlySnoringHeader(hours: List<SnoringHour>) {
    val title = stringResource(R.string.hourly_snoring_title)
    val titleStyle = MaterialTheme.typography.titleMedium
    if (hours.isEmpty()) {
        HourlyTitle(title)
        return
    }
    val start = hours.first().start
    val end = hours.last().endExclusive
    val format = DateTimeFormatter.ofPattern(if (start.until(end, ChronoUnit.MINUTES) == 0L) "HH:mm:ss" else "HH:mm")
    val range = stringResource(R.string.hourly_snoring_range, start.format(format), end.format(format))
    val rangeStyle = MaterialTheme.typography.bodySmall
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textWidth = with(density) {
        (measurer.measure(title, titleStyle).size.width + measurer.measure(range, rangeStyle).size.width).toDp()
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= textWidth + 36.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                HourlyTitle(title, Modifier.weight(1f))
                HourlyNote(range)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HourlyTitle(title)
                HourlyNote(range, Modifier.align(Alignment.End))
            }
        }
    }
}

@Composable
private fun HourlyTitle(title: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(R.drawable.ic_chart), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.tertiary)
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun hourlyRows(hours: List<SnoringHour>): List<HourlySnoringRow> {
    val firstDate = hours.first().start.toLocalDate()
    val repeatedHours = hours.groupingBy { it.start.toLocalDateTime().truncatedTo(ChronoUnit.HOURS) }
        .eachCount()
    val hourFormat = DateTimeFormatter.ofPattern("HH")
    val minutes = DateTimeFormatter.ofPattern("HH:mm")
    val seconds = DateTimeFormatter.ofPattern("HH:mm:ss")
    val dateFormat = DateTimeFormatter.ofPattern("M/d")
    return hours.mapIndexed { index, hour ->
        val date = hour.start.toLocalDate()
        val changedDay = index > 0 && date != hours[index - 1].start.toLocalDate()
        val dayHeading = when {
            !changedDay -> null
            date == firstDate.plusDays(1) -> stringResource(R.string.hourly_snoring_next_day)
            else -> date.format(dateFormat)
        }
        val clockHour = hour.start.toLocalDateTime().truncatedTo(ChronoUnit.HOURS)
        val label = stringResource(R.string.hourly_snoring_hour, hour.start.format(hourFormat))
        val hourLabel = if (repeatedHours.getValue(clockHour) > 1) {
            stringResource(R.string.hourly_snoring_repeated_hour, label, hour.start.offset.id)
        } else label
        // DST 경계에서 구간 종료 시각은 해당 막대 시작의 오프셋으로 표현한다.
        val end = hour.endExclusive.withZoneSameInstant(hour.start.offset)
        val partialStart = index > 0 && hour.start.toLocalDateTime() != clockHour
        val partialEnd = index < hours.lastIndex && end.toLocalDateTime() != clockHour.plusHours(1)
        val clockFormat = if (hour.start.until(end, ChronoUnit.MINUTES) == 0L) seconds else minutes
        val rangeNote = when {
            partialStart && partialEnd -> stringResource(R.string.hourly_snoring_range,
                hour.start.format(clockFormat), end.format(clockFormat))
            partialStart -> stringResource(R.string.hourly_snoring_from, hour.start.format(clockFormat))
            partialEnd -> stringResource(R.string.hourly_snoring_until, end.format(clockFormat))
            else -> null
        }
        HourlySnoringRow(
            hourLabel = hourLabel,
            count = hour.count.takeUnless { hour.fullyMissing && it == 0 },
            dayHeading = dayHeading,
            rangeNote = rangeNote,
            partialGap = hour.missingMs > 0 && (!hour.fullyMissing || hour.count > 0),
        )
    }
}

@Composable
private fun HourlySnoringRows(rows: List<HourlySnoringRow>) {
    val style = MaterialTheme.typography.bodyMedium
    val countLabels = rows.map { row ->
        row.count?.let { stringResource(R.string.hourly_snoring_count, it) }
            ?: stringResource(R.string.hourly_snoring_gap)
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelWidth = with(density) {
        rows.maxOf { measurer.measure(it.hourLabel, style).size.width }.toDp() + 1.dp
    }
    val countWidth = with(density) {
        countLabels.maxOf { measurer.measure(it, style.copy(fontWeight = FontWeight.Bold)).size.width }.toDp() + 1.dp
    }
    val maximum = rows.maxOf { it.count ?: 0 }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < labelWidth + countWidth + 68.dp
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEachIndexed { index, row ->
                row.dayHeading?.let { HourlyDayHeading(it) }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val highlight = maximum > 0 && row.count == maximum
                    val fraction = if (maximum > 0) (row.count ?: 0).toFloat() / maximum else 0f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(row.hourLabel, modifier = if (stacked) Modifier.weight(1f) else Modifier.width(labelWidth), style = style)
                        if (!stacked) HourlyBar(fraction, Modifier.weight(1f))
                        Text(
                            countLabels[index],
                            modifier = if (stacked) Modifier.weight(1f) else Modifier.width(countWidth),
                            style = style,
                            color = if (row.count == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.End,
                        )
                    }
                    if (stacked && fraction > 0f) HourlyBar(fraction, Modifier.fillMaxWidth())
                    val noteModifier = if (stacked) Modifier else Modifier.padding(start = labelWidth + 10.dp)
                    row.rangeNote?.let { HourlyNote(it, noteModifier) }
                    if (row.partialGap) {
                        HourlyNote(stringResource(R.string.hourly_snoring_partial_gap), noteModifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyBar(fraction: Float, modifier: Modifier) {
    Box(modifier.height(8.dp)) {
        if (fraction > 0f) {
            Box(
                Modifier.widthIn(min = 1.dp).fillMaxWidth(fraction).height(8.dp)
                    .background(MaterialTheme.colorScheme.tertiary, CircleShape)
            )
        }
    }
}

@Composable
private fun HourlyNote(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HourlyDayHeading(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        HourlyNote(text)
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Preview(name = "자정 경과 · 누락", locale = "ko", widthDp = 360)
@Preview(name = "큰 글씨", locale = "ko", widthDp = 320, fontScale = 2f)
@Composable
private fun HourlySnoringSamplePreview() {
    val start = ZonedDateTime.parse("2026-12-29T23:30:00+09:00[Asia/Seoul]")
    val hour = 3_600_000L
    val counts = listOf(3, 7, 11, 0, 2)
    val events = counts.flatMapIndexed { index, count ->
        val offset = if (index == 0) 0L else hour / 2 + (index - 1) * hour
        List(count) { event -> TimeSpan(offset + event * 1000L, offset + event * 1000L + 500) }
    }
    val elapsed = 4 * hour + 45 * 60_000
    val gaps = listOf(TimeSpan(4 * hour, elapsed))
    HourlySnoringPreview(RecordingStatistics.calculate(
        validMs = 4 * hour,
        snoring = events,
        gaps = gaps,
        window = RecordingWindow(start.toInstant().toEpochMilli(), elapsed, start.zone),
    ).snoringByHour)
}

@Preview(name = "모두 0회", locale = "ko", widthDp = 360)
@Composable
private fun HourlySnoringZeroPreview() {
    val start = ZonedDateTime.parse("2026-12-29T23:00:00+09:00[Asia/Seoul]")
    HourlySnoringPreview(listOf(
        SnoringHour(start, start.plusHours(1), 0, 0),
        SnoringHour(start.plusHours(1), start.plusHours(2), 0, 0),
    ))
}

@Preview(name = "계산 불가", locale = "ko", widthDp = 360)
@Composable
private fun HourlySnoringUnavailablePreview() {
    HourlySnoringPreview(emptyList())
}

@Composable
private fun HourlySnoringPreview(rows: List<SnoringHour>) {
    SleepManagerTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp)) {
                HourlySnoringCard(rows)
            }
        }
    }
}
