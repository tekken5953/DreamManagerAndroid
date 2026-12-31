package app.sleepmanager.ui.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sleepmanager.R
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.*
import app.sleepmanager.ui.session.RecordLoad
import app.sleepmanager.ui.session.duration
import app.sleepmanager.ui.session.historyDuration
import app.sleepmanager.ui.theme.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RecordingColor = Color(0xFF9EB2CC)
private val SpeechColor = Color(0xFFA8CDFF)
private val NoiseColor = Color(0xFFFFC39F)

@Composable
internal fun StatisticsScreen(
    viewModel: StatisticsViewModel,
    onBack: () -> Unit,
    onStartRecording: () -> Unit,
    onOpenRecords: (List<String>) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onOpenExcludedRecords: (List<String>) -> Unit = onOpenRecords,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StatisticsContent(state, onBack, viewModel::selectType, viewModel::previous, viewModel::next,
        viewModel::selectMetric, { viewModel.selectDate(null) }, viewModel::retry,
        onStartRecording, onOpenRecords, onOpenHistory, modifier, listState, onSelectDate = viewModel::selectDate,
        onOpenExcludedRecords = onOpenExcludedRecords)
}

@Composable
internal fun StatisticsContent(
    state: StatisticsUiState,
    onBack: () -> Unit,
    onType: (StatisticsPeriodType) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onMetric: (SnoringMetric) -> Unit,
    onClearDate: () -> Unit,
    onRetry: () -> Unit,
    onStartRecording: () -> Unit,
    onOpenRecords: (List<String>) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onSelectDate: (LocalDate) -> Unit = {},
    onOpenExcludedRecords: (List<String>) -> Unit = onOpenRecords,
) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    // 드래그 중에는 확정된 선택 카드와 목록 위치를 유지한다.
    var previewDate by remember(state.period) { mutableStateOf<LocalDate?>(null) }
    val highlighted = previewDate ?: state.selectedDate
    val days = state.comparison?.current?.days.orEmpty()
    val recordingGraph = remember(days) { dailyGraph(days, GraphUnit.HOURS) { it.validMs / 3_600_000.0 } }
    val snoreGraph = remember(days, state.metric) { snoringGraph(days, state.metric) }
    val speechGraph = remember(days) { dailyGraph(days, GraphUnit.COUNT) { it.sleepTalking?.count?.toDouble() } }
    val noiseGraph = remember(days) { dailyGraph(days, GraphUnit.COUNT) { it.unclassifiedCount?.toDouble() } }
    val axisWidth = graphAxisWidth(listOf(recordingGraph, snoreGraph, speechGraph, noiseGraph))
    val onPreview: (LocalDate?) -> Unit = { previewDate = it }
    val onSelect: (LocalDate) -> Unit = {
        previewDate = null
        onSelectDate(it)
    }
    if (showInfo) StatisticsInfo { showInfo = false }
    Column(modifier.fillMaxSize()) {
        NightHeading(stringResource(R.string.period_statistics_title), R.drawable.ic_chart, onBack = onBack,
            trailing = {
                IconButton(onClick = { showInfo = true }) {
                    Icon(painterResource(R.drawable.ic_info), stringResource(R.string.period_info))
                }
            })
        PeriodNavigation(state, onType, onPrevious, onNext)
        val result = state.result
        // 재조회 중에는 기존 목록의 스크롤 위치를 소비하지 않는다.
        if (result !is RecordLoad.Loaded) {
            Column(Modifier.weight(1f).padding(horizontal = 20.dp, vertical = 16.dp)) {
                NightPanel {
                    if (result == RecordLoad.Loading) Text(stringResource(R.string.history_loading))
                    else {
                        Text(stringResource(R.string.history_error), color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.period_retry)) }
                    }
                }
            }
        } else LazyColumn(
            Modifier.weight(1f), state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = if (state.emptyReason != null && state.selectedDay == null) Arrangement.Center
                else Arrangement.spacedBy(12.dp),
        ) {
            val current = result.value.current
            state.selectedDay?.let { day ->
                item(key = "selected") { SelectedDayCard(day, onClearDate, onOpenRecords, onOpenHistory, onOpenExcludedRecords) }
            }
            val empty = state.emptyReason
            if (empty != null) item(key = "empty") {
                EmptyStatistics(empty, current, onStartRecording, onOpenExcludedRecords, onOpenHistory)
            } else {
                item(key = "recording") {
                    RecordingCard(current, onOpenExcludedRecords) {
                DailyStatisticsGraph(recordingGraph, stringResource(R.string.period_recording), RecordingColor,
                    64.dp, axisWidth, highlighted, onPreview, onSelect,
                    hint = stringResource(R.string.period_graph_select_hint))
                    }
                }
                item(key = "snoring") {
                    DetectionCard(R.string.clip_type_snoring, Mint, current.snoring, result.value.snoringChange) {
                        MetricSelector(state.metric, onMetric)
                        DailyStatisticsGraph(snoreGraph, stringResource(R.string.clip_type_snoring), Mint,
                            112.dp, axisWidth, highlighted, onPreview, onSelect)
                    }
                }
                item(key = "speech") {
                    DetectionCard(R.string.clip_type_speech, SpeechColor, current.sleepTalking, result.value.sleepTalkingChange) {
                        val speech = current.sleepTalking
                        Text(if (speech == null) stringResource(R.string.period_speech_unknown)
                        else stringResource(R.string.period_speech_coverage, current.speechDays, historyDuration(speech.validMs)),
                            style = MaterialTheme.typography.bodySmall)
                        DailyStatisticsGraph(speechGraph, stringResource(R.string.clip_type_speech), SpeechColor,
                            80.dp, axisWidth, highlighted, onPreview, onSelect)
                    }
                }
                item(key = "noise") {
                    NightPanel {
                        NightLabel(stringResource(R.string.period_unclassified), R.drawable.ic_wave, NoiseColor)
                        CountAndChange(current.unclassifiedCount, result.value.unclassifiedChange, NoiseColor)
                        DailyStatisticsGraph(noiseGraph, stringResource(R.string.period_unclassified), NoiseColor,
                            56.dp, axisWidth, highlighted, onPreview, onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodNavigation(state: StatisticsUiState, onType: (StatisticsPeriodType) -> Unit, onPrevious: () -> Unit, onNext: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
            Row(Modifier.fillMaxWidth().selectableGroup().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StatisticsPeriodType.entries.forEach { type ->
                val selected = state.period.type == type
                Surface(
                    modifier = Modifier.weight(1f).selectable(selected, role = Role.Tab, onClick = { onType(type) }),
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) Color(0xFF16413D) else Color.Transparent,
                ) {
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(if (type == StatisticsPeriodType.WEEK) R.string.period_week else R.string.period_month),
                            color = if (selected) Mint else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val previous: @Composable () -> Unit = {
                IconButton(onClick = onPrevious) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.period_previous))
                }
            }
            val next: @Composable () -> Unit = {
                IconButton(onClick = onNext, enabled = state.canGoNext) {
                    Icon(painterResource(R.drawable.ic_arrow_right), stringResource(R.string.period_next))
                }
            }
            val label: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(rangeLabel(state.period.range, state.period.type == StatisticsPeriodType.WEEK),
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.period_comparison, rangeLabel(state.comparisonRange)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center)
                }
            }
            if (LocalDensity.current.fontScale > 1.3f && maxWidth < 400.dp) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    label()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        previous()
                        next()
                    }
                }
            } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                previous()
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { label() }
                next()
            }
        }
    }
}

@Composable
private fun rangeLabel(range: StatisticsDateRange, showWeekday: Boolean = false): String {
    val end = range.endExclusive.minusDays(1)
    val suffix = if (showWeekday) " (EEE)" else ""
    val first = range.start.format(DateTimeFormatter.ofPattern("yyyy.MM.dd" + suffix, Locale.KOREAN))
    val last = end.format(DateTimeFormatter.ofPattern((if (range.start.year == end.year) "MM.dd" else "yyyy.MM.dd") + suffix, Locale.KOREAN))
    return stringResource(R.string.period_range, first, last)
}

@Composable
private fun RecordingCard(current: PeriodStatistics, onOpenRecords: (List<String>) -> Unit, graph: @Composable () -> Unit) {
    NightPanel {
        NightLabel(stringResource(R.string.period_recording), R.drawable.ic_night, RecordingColor)
        ResponsiveMetrics(
            { MetricValue(stringResource(R.string.period_valid_days_label), stringResource(R.string.period_days_value, current.validDays, current.days.size)) },
            { MetricValue(stringResource(R.string.period_total_time), historyDuration(current.validMs)) },
            { MetricValue(stringResource(R.string.period_average_time), current.averageDailyValidMs?.let { historyDuration(it.toLong()) } ?: unavailable()) },
        )
        ShortNotice(current, onOpenRecords)
        graph()
        StatisticsLegend()
    }
}

@Composable
private fun ResponsiveMetrics(vararg items: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { it() } }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { item -> Box(Modifier.weight(1f)) { item() } }
            }
        }
    }
}

@Composable
private fun CountAndChange(value: Int?, change: Int?, color: Color) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val countText: @Composable () -> Unit = { Text(count(value), style = MaterialTheme.typography.headlineMedium, color = color) }
        val badge: @Composable () -> Unit = {
            change?.let {
                Surface(shape = CircleShape, color = color.copy(alpha = 0.10f), contentColor = color) {
                    Text(stringResource(R.string.period_change_label, stringResource(R.string.period_count_change, it)),
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (maxWidth < 250.dp || LocalDensity.current.fontScale > 1.3f) {
            Column {
                countText()
                badge()
            }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { countText() }
            badge()
        }
    }
}

@Composable
private fun DetectionCard(title: Int, color: Color, totals: DetectionTotals?, change: DetectionChange?, content: @Composable () -> Unit) {
    NightPanel {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f
            val label: @Composable () -> Unit = { NightLabel(stringResource(title), R.drawable.ic_wave, color) }
            val time: @Composable () -> Unit = {
                Text(stringResource(R.string.period_duration_short, totals?.let { compactDuration(it.durationMs) } ?: unavailable()),
                    style = MaterialTheme.typography.bodySmall)
            }
            if (stacked) Column {
                label()
                time()
            }
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { label() }
                time()
            }
        }
        CountAndChange(totals?.count, change?.count, color)
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
            val ratio: @Composable () -> Unit = {
                MetricValue(stringResource(R.string.period_ratio), percent(totals?.durationPercent),
                    change?.let { stringResource(R.string.period_ratio_change, it.percentagePoints) })
            }
            val hourly: @Composable () -> Unit = {
                MetricValue(stringResource(R.string.statistics_hourly_label),
                    totals?.let { stringResource(R.string.period_hourly_value, it.hourlyCount) } ?: unavailable(),
                    change?.let { stringResource(R.string.period_hourly_change, it.hourlyCount) })
            }
            if (maxWidth < 250.dp || LocalDensity.current.fontScale > 1.3f) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ratio()
                    hourly()
                }
            } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { ratio() }
                Box(Modifier.weight(1f)) { hourly() }
            }
        }
        }
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricSelector(metric: SnoringMetric, onMetric: (SnoringMetric) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SnoringMetric.entries.forEach {
            val label = when (it) {
                SnoringMetric.COUNT -> R.string.period_count
                SnoringMetric.DURATION_PERCENT -> R.string.period_ratio
                SnoringMetric.HOURLY_COUNT -> R.string.statistics_hourly_label
            }
            FilterChip(selected = metric == it, onClick = { onMetric(it) }, label = { Text(stringResource(label)) })
        }
    }
}

@Composable
private fun MetricValue(label: String, value: String, change: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
        change?.let { ChangeText(it) }
    }
}

@Composable
private fun ChangeText(value: String) = Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable private fun unavailable() = stringResource(R.string.statistics_unavailable)
@Composable private fun count(value: Int?) = value?.let { stringResource(R.string.statistics_integer_count, it) } ?: unavailable()
@Composable private fun percent(value: Double?) = value?.let { stringResource(R.string.statistics_percent, it) } ?: unavailable()
@Composable
private fun compactDuration(ms: Long): String = when {
    ms >= 3_600_000L -> duration(ms)
    ms >= 60_000L -> stringResource(R.string.statistics_minutes_seconds, ms / 60_000, ms / 1000 % 60)
    else -> historyDuration(ms)
}

@Composable
private fun ShortNotice(current: PeriodStatistics, onOpenRecords: (List<String>) -> Unit) {
    if (current.shortCompletedCount == 0) Text(stringResource(R.string.period_minimum), style = MaterialTheme.typography.bodySmall)
    else TextButton(onClick = { onOpenRecords(current.days.flatMap { it.day.shortCompleted }.map { it.id }) }) {
        Text(stringResource(R.string.period_short_count, current.shortCompletedCount))
    }
}

@Composable
private fun EmptyStatistics(reason: StatisticsEmptyReason, current: PeriodStatistics, onStartRecording: () -> Unit,
                            onOpenRecords: (List<String>) -> Unit, onOpenHistory: () -> Unit) {
    NightPanel {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(56.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(if (reason == StatisticsEmptyReason.NO_RECORDINGS) R.drawable.ic_night else R.drawable.ic_clock),
                    contentDescription = null, tint = if (reason == StatisticsEmptyReason.NO_RECORDINGS) RecordingColor else NoiseColor)
            }
            Text(stringResource(if (reason == StatisticsEmptyReason.NO_RECORDINGS) R.string.period_no_recording else R.string.period_no_eligible),
                style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        if (reason == StatisticsEmptyReason.NO_RECORDINGS) {
            Text(stringResource(R.string.period_no_recording_description), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onStartRecording, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.period_record_start)) }
        } else {
            Text(stringResource(R.string.period_minimum))
            if (current.shortCompletedCount > 0) {
                Text(stringResource(R.string.period_short_count, current.shortCompletedCount))
                OutlinedButton(onClick = { onOpenRecords(current.days.flatMap { it.day.shortCompleted }.map { it.id }) },
                    modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.period_excluded_records))
                }
            }
            if (reason == StatisticsEmptyReason.OTHER_EXCLUDED) {
                OutlinedButton(onClick = onOpenHistory, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.history_title)) }
            }
        }
    }
}

@Composable
private fun SelectedDayCard(
    day: DailyStatistics, onClear: () -> Unit, onOpenRecords: (List<String>) -> Unit,
    onOpenHistory: () -> Unit, onOpenExcludedRecords: (List<String>) -> Unit,
) {
    NightPanel {
        Text(day.day.date.format(DateTimeFormatter.ofPattern("yyyy.MM.dd (EEE)", Locale.KOREAN)), style = MaterialTheme.typography.titleMedium)
        if (day.day.included.isNotEmpty()) {
            MetricValue(stringResource(R.string.statistics_valid_label), historyDuration(day.validMs))
            HorizontalDivider()
            ResponsiveMetrics(
                { MetricValue(stringResource(R.string.clip_type_snoring), count(day.snoring?.count), percent(day.snoring?.durationPercent)) },
                { MetricValue(stringResource(R.string.clip_type_speech), count(day.sleepTalking?.count), percent(day.sleepTalking?.durationPercent)) },
                { MetricValue(stringResource(R.string.period_unclassified), count(day.unclassifiedCount)) },
            )
            Button(onClick = { onOpenRecords(day.day.included.map { it.id }) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.history_detail))
            }
        } else {
            Text(stringResource(when (day.day.status) {
                StatisticsDayStatus.SHORT_ONLY -> R.string.period_day_short
                StatisticsDayStatus.OTHER_EXCLUDED -> R.string.period_day_other
                StatisticsDayStatus.FUTURE -> R.string.period_day_future
                else -> R.string.period_day_missing
            }))
            if (day.day.otherExcluded.isNotEmpty()) TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.history_title)) }
        }
        if (day.day.shortCompleted.isNotEmpty()) TextButton(onClick = { onOpenExcludedRecords(day.day.shortCompleted.map { it.id }) }) {
            Text(stringResource(R.string.period_short_count, day.day.shortCompleted.size))
        }
        TextButton(onClick = onClear) { Text(stringResource(R.string.period_select_clear)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatisticsLegend() {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(R.string.period_day_missing to Color.Gray, R.string.period_day_short to NoiseColor,
            R.string.period_day_zero to Mint, R.string.period_day_unknown to Color.Gray,
            R.string.period_day_other to Color.Gray, R.string.period_day_future to MaterialTheme.colorScheme.outlineVariant).forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Canvas(Modifier.size(width = 12.dp, height = 8.dp)) {
                    if (label == R.string.period_day_zero) {
                        drawRoundRect(color, size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()),
                            topLeft = androidx.compose.ui.geometry.Offset(0f, size.height / 2), cornerRadius = CornerRadius(1.dp.toPx()))
                    } else if (label == R.string.period_day_future) {
                        drawCircle(color, radius = 3.dp.toPx())
                    } else {
                        drawRoundRect(color, cornerRadius = CornerRadius(2.dp.toPx()),
                            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))))
                    }
                }
                Text(stringResource(label), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StatisticsInfo(onClose: () -> Unit) {
    NightDialog(stringResource(R.string.period_info), R.drawable.ic_info, onClose, stringResource(R.string.period_info_close), onClose) {
        listOf(R.string.period_info_eligibility, R.string.period_info_dates, R.string.period_info_metrics,
            R.string.period_info_comparison, R.string.period_info_legacy).forEach { Text(stringResource(it)) }
    }
}

@Preview(name = "주간 · 날짜 선택", locale = "ko", widthDp = 360, heightDp = 800)
@Preview(name = "큰 글씨", locale = "ko", widthDp = 320, heightDp = 800, fontScale = 1.8f)
@Composable
private fun WeeklyStatisticsPreview() = StatisticsPreview(StatisticsPeriodType.WEEK, selected = true)

@Preview(name = "월간", locale = "ko", widthDp = 360, heightDp = 800)
@Composable
private fun MonthlyStatisticsPreview() = StatisticsPreview(StatisticsPeriodType.MONTH)

@Preview(name = "빈 화면", locale = "ko", widthDp = 360, heightDp = 800)
@Composable
private fun EmptyStatisticsPreview() = StatisticsPreview(StatisticsPeriodType.WEEK, empty = true)

@Preview(name = "짧은 기록", locale = "ko", widthDp = 360, heightDp = 800)
@Composable
private fun ShortStatisticsPreview() = StatisticsPreview(StatisticsPeriodType.WEEK, short = true)

@Preview(name = "이전 기록 · 음성 분석 미확인", locale = "ko", widthDp = 360, heightDp = 800)
@Composable
private fun LegacyStatisticsPreview() = StatisticsPreview(StatisticsPeriodType.WEEK, legacy = true)

@Composable
private fun StatisticsPreview(
    type: StatisticsPeriodType, selected: Boolean = false, empty: Boolean = false,
    short: Boolean = false, legacy: Boolean = false,
) {
    val today = LocalDate.of(2026, 12, 31)
    val zone = ZoneId.of("Asia/Seoul")
    val period = StatisticsPeriod.containing(type, today)
    val hour = 3_600_000L
    val sessions = when {
        empty -> emptyList()
        short -> listOf(StatisticsSession("short", today.atStartOfDay(zone).toInstant().toEpochMilli(), hour / 2, true))
        else -> listOf(
            StatisticsSession("a", today.atStartOfDay(zone).toInstant().toEpochMilli(), 8 * hour, true, if (legacy) null else true),
            StatisticsSession("b", period.comparisonRange(today).start.atStartOfDay(zone).toInstant().toEpochMilli(), 6 * hour, true),
        )
    }
    val events = listOf(
        StatisticsEvent("a", NoiseType.SUSPECTED_SNORING, TimeSpan(0, 60_000)),
        StatisticsEvent("b", NoiseType.SUSPECTED_SNORING, TimeSpan(0, 30_000)),
    ) + if (legacy) emptyList() else listOf(StatisticsEvent("a", NoiseType.SUSPECTED_SLEEP_TALKING, TimeSpan(70_000, 90_000)))
    val comparison = StatisticsComparison.calculate(period, today, sessions, events, zone)
    SleepManagerTheme {
        Surface {
            StatisticsContent(StatisticsUiState(period, today, today.takeIf { selected }, result = RecordLoad.Loaded(comparison)),
                {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
    }
}
