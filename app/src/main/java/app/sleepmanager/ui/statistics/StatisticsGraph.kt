package app.sleepmanager.ui.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun graphAxisWidth(graphs: List<StatisticsGraph>): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodySmall
    val width = graphs.maxOfOrNull { measurer.measure(axisLabel(it.maximum, it.unit), style).size.width } ?: 0
    return with(LocalDensity.current) { width.toDp() + 8.dp }
}

private fun axisLabel(value: Double, unit: GraphUnit): String {
    val format = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 6 }
    val suffix = when (unit) {
        GraphUnit.HOURS -> "h"
        GraphUnit.COUNT -> "건"
        GraphUnit.PERCENT -> "%"
        GraphUnit.HOURLY -> "/h"
    }
    return format.format(value) + suffix
}

internal fun graphStatusLabel(status: GraphDayStatus): Int = when (status) {
    GraphDayStatus.VALUE -> R.string.period_day_zero
    GraphDayStatus.MISSING -> R.string.period_day_missing
    GraphDayStatus.SHORT -> R.string.period_day_short
    GraphDayStatus.EXCLUDED -> R.string.period_day_other
    GraphDayStatus.UNKNOWN -> R.string.period_day_unknown
    GraphDayStatus.FUTURE -> R.string.period_day_future
}

@Composable
internal fun DailyStatisticsGraph(
    graph: StatisticsGraph,
    title: String,
    color: Color,
    height: Dp,
    axisWidth: Dp,
    selected: LocalDate?,
    onPreview: (LocalDate?) -> Unit,
    onSelect: (LocalDate) -> Unit,
    hint: String = "",
) {
    if (graph.days.isEmpty()) return
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodySmall
    val foreground = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val missing = foreground.copy(alpha = 0.65f)
    val density = LocalDensity.current
    val axisPx = with(density) { axisWidth.toPx() }
    val labelHeight = with(density) { measurer.measure("31", style).size.height.toDp() }
    val selectedDay = graph.days.find { it.date == selected }
    val highlighted = selectedDay ?: graph.days.lastOrNull { it.status != GraphDayStatus.FUTURE }
    val nowPreview by rememberUpdatedState(onPreview)
    val nowSelect by rememberUpdatedState(onSelect)
    val nowGraph by rememberUpdatedState(graph)
    val prevLabel = stringResource(R.string.period_graph_previous_day)
    val nextLabel = stringResource(R.string.period_graph_next_day)
    val description = highlighted?.let { point -> graphDayDescription(point, graph.unit) }.orEmpty()
    val monthly = graph.days.size > 7
    val labels = graph.days.map { if (monthly) it.date.dayOfMonth.toString() else it.date.format(DateTimeFormatter.ofPattern("EEE", Locale.KOREAN)) }
    val labelLayouts = labels.map { measurer.measure(it, style) }
    val ticks = if (graph.maximum == 0.0) listOf(0.0) else listOf(graph.maximum, 0.0)
    val tickLayouts = ticks.map { measurer.measure(axisLabel(it, graph.unit), style) }
    val plotHeight = height
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val summaryLines = if (density.fontScale > 1.3f) 2 else 1
        Text(selectedDay?.let { graphDayDescription(it, graph.unit) } ?: hint,
            color = if (selectedDay == null) foreground else color, style = style,
            modifier = Modifier.fillMaxWidth(), minLines = summaryLines, maxLines = summaryLines, overflow = TextOverflow.Ellipsis)
        Canvas(
            Modifier.fillMaxWidth().height(plotHeight + labelHeight * 2 + 8.dp)
                .semantics {
                    contentDescription = title
                    stateDescription = description
                    customActions = listOf(
                        CustomAccessibilityAction(prevLabel) { graph.moveDate(selected, -1)?.let { nowSelect(it); true } ?: false },
                        CustomAccessibilityAction(nextLabel) { graph.moveDate(selected, 1)?.let { nowSelect(it); true } ?: false },
                    )
                }
                .pointerInput(graph.days.map { it.date }, axisPx) {
                    detectTapGestures { point ->
                        nowGraph.dateAt(point.x - axisPx, size.width - axisPx)?.let(nowSelect)
                    }
                }
                .pointerInput(graph.days.map { it.date }, graph.unit, axisPx) {
                    var dragging = false
                    var candidate: LocalDate? = null
                    try {
                        detectHorizontalDragGestures(
                            onDragStart = { point ->
                                dragging = true
                                candidate = nowGraph.dateAt(point.x - axisPx, size.width - axisPx)
                                nowPreview(candidate)
                            },
                            onDragCancel = {
                                dragging = false
                                candidate = null
                                nowPreview(null)
                            },
                            onDragEnd = {
                                dragging = false
                                candidate?.let(nowSelect)
                                candidate = null
                                nowPreview(null)
                            },
                        ) { change, _ ->
                            candidate = nowGraph.dateAt(change.position.x - axisPx, size.width - axisPx)
                            nowPreview(candidate)
                        }
                    } finally {
                        if (dragging) nowPreview(null)
                    }
                },
        ) {
            val width = size.width - axisPx
            if (width <= 0) return@Canvas
            val slot = width / graph.days.size
            val top = labelHeight.toPx() / 2
            val bottom = top + plotHeight.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
            val barWidth = (slot * 0.56f).coerceAtLeast(1f).coerceAtMost(slot)
            fun center(index: Int) = axisPx + slot * (index + 0.5f)
            fun y(value: Double) = if (graph.maximum > 0) bottom - (value / graph.maximum).toFloat().coerceIn(0f, 1f) * (bottom - top) else bottom
            ticks.forEachIndexed { index, tick ->
                val y = y(tick)
                drawLine(grid, Offset(axisPx, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(), pathEffect = dash)
                val layout = tickLayouts[index]
                drawText(layout, color = foreground, topLeft = Offset(axisPx - layout.size.width - 4.dp.toPx(), y - layout.size.height / 2f))
            }
            var prior: Offset? = null
            graph.days.forEachIndexed { index, day ->
                val x = center(index)
                val active = day.date == selected
                val tint = color.copy(alpha = if (selected == null || active) 1f else 0.35f)
                if (active) drawRoundRect(color.copy(alpha = 0.12f), Offset(x - slot / 2, top),
                    Size(slot, bottom - top), CornerRadius(3.dp.toPx()))
                val value = day.value
                if (value != null) {
                    val point = Offset(x, y(value))
                    if (graph.line) {
                        prior?.let { drawLine(tint, it, point, strokeWidth = 2.dp.toPx()) }
                        drawCircle(tint, radius = minOf(2.5.dp.toPx(), slot / 3), center = point.copy(y = point.y.coerceAtMost(bottom - 1.dp.toPx())))
                        prior = point
                    } else {
                        val barHeight = (bottom - point.y).coerceAtLeast(2.dp.toPx())
                        drawRoundRect(tint, Offset(x - barWidth / 2, bottom - barHeight),
                            Size(barWidth, barHeight), CornerRadius(minOf(4.dp.toPx(), barWidth / 2)))
                    }
                } else {
                    prior = null
                    if (day.status != GraphDayStatus.FUTURE) {
                        val marker = if (day.status == GraphDayStatus.SHORT) Color(0xFFFFC39F) else missing
                        drawRoundRect(marker, Offset(x - barWidth / 2, bottom - 5.dp.toPx()),
                            Size(barWidth, 5.dp.toPx()), CornerRadius(2.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = dash))
                    }
                }
            }
            val requiredWidth = labelLayouts.maxOf { it.size.width }.toFloat() + 4.dp.toPx()
            graphLabelIndices(labels.size, monthly, slot, requiredWidth).forEach { index ->
                val layout = labelLayouts[index]
                val tint = when {
                    graph.days[index].date == selected -> color
                    graph.days[index].status == GraphDayStatus.FUTURE -> foreground.copy(alpha = 0.35f)
                    else -> foreground
                }
                drawText(layout, color = tint, topLeft = Offset(
                    (center(index) - layout.size.width / 2f).coerceIn(axisPx, (size.width - layout.size.width).coerceAtLeast(axisPx)),
                    bottom + 4.dp.toPx(),
                ))
            }
        }
    }
}

@Composable
private fun graphDayDescription(day: GraphDay, unit: GraphUnit): String {
    val date = day.date.format(DateTimeFormatter.ofPattern("M.d (EEE)", Locale.KOREAN))
    val value = day.value
    val label = if (value == null) stringResource(graphStatusLabel(day.status))
    else when (unit) {
        GraphUnit.HOURS -> app.sleepmanager.ui.session.historyDuration((value * 3_600_000).toLong())
        GraphUnit.COUNT -> stringResource(R.string.statistics_integer_count, value.toInt())
        GraphUnit.PERCENT -> stringResource(R.string.statistics_percent, value)
        GraphUnit.HOURLY -> stringResource(R.string.period_hourly_value, value)
    }
    return stringResource(R.string.period_graph_day_value, date, label)
}
