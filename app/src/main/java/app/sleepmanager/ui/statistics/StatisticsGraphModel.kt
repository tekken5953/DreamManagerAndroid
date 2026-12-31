package app.sleepmanager.ui.statistics

import app.sleepmanager.domain.session.DailyStatistics
import app.sleepmanager.domain.session.StatisticsDayStatus
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

internal enum class GraphUnit { HOURS, COUNT, PERCENT, HOURLY }
internal enum class GraphDayStatus { VALUE, MISSING, SHORT, EXCLUDED, UNKNOWN, FUTURE }

internal data class GraphDay(val date: LocalDate, val value: Double?, val status: GraphDayStatus)

internal data class StatisticsGraph(val days: List<GraphDay>, val unit: GraphUnit) {
    val line = unit == GraphUnit.PERCENT || unit == GraphUnit.HOURLY
    val maximum = graphMaximum(days.maxOfOrNull { it.value ?: 0.0 } ?: 0.0, unit)

    fun dateAt(x: Float, width: Float): LocalDate? {
        if (days.isEmpty() || width <= 0f || !x.isFinite()) return null
        val index = floor(x / width * days.size).toInt().coerceIn(days.indices)
        return days[index].takeUnless { it.status == GraphDayStatus.FUTURE }?.date
    }

    fun moveDate(selected: LocalDate?, direction: Int): LocalDate? {
        val available = days.filter { it.status != GraphDayStatus.FUTURE }
        if (available.isEmpty()) return null
        val index = available.indexOfFirst { it.date == selected }
        return if (index == -1) available.last().date else available.getOrNull(index + direction)?.date
    }
}

internal fun graphMaximum(value: Double, unit: GraphUnit): Double {
    if (value <= 0.0) return 0.0
    val magnitude = 10.0.pow(floor(log10(value)))
    val step = listOf(1.0, 2.0, 5.0, 10.0).first { it * magnitude >= value } * magnitude
    return if (unit == GraphUnit.COUNT) ceil(step).coerceAtLeast(1.0) else step
}

internal fun graphLabelIndices(count: Int, monthly: Boolean, slotWidth: Float, labelWidth: Float): List<Int> {
    if (count <= 0) return emptyList()
    if (count == 1) return listOf(0)
    val candidates = if (monthly) listOf(0, 4, 9, 14, 19, 24, count - 1).distinct().filter { it < count }
        else (0 until count).toList()
    val selected = mutableListOf(0)
    for (index in candidates.drop(1).dropLast(1)) {
        if ((index - selected.last()) * slotWidth >= labelWidth &&
            (count - 1 - index) * slotWidth >= labelWidth) selected.add(index)
    }
    if ((count - 1) * slotWidth >= labelWidth) selected.add(count - 1)
    return selected
}

internal fun dailyGraph(days: List<DailyStatistics>, unit: GraphUnit, value: (DailyStatistics) -> Double?) =
    StatisticsGraph(days.map { day ->
        val measured = value(day).takeIf { day.day.status == StatisticsDayStatus.INCLUDED }
        val status = when (day.day.status) {
            StatisticsDayStatus.FUTURE -> GraphDayStatus.FUTURE
            StatisticsDayStatus.NO_RECORDING -> GraphDayStatus.MISSING
            StatisticsDayStatus.SHORT_ONLY -> GraphDayStatus.SHORT
            StatisticsDayStatus.OTHER_EXCLUDED -> GraphDayStatus.EXCLUDED
            StatisticsDayStatus.INCLUDED -> if (measured == null) GraphDayStatus.UNKNOWN else GraphDayStatus.VALUE
        }
        GraphDay(day.day.date, measured, status)
    }, unit)

internal fun snoringGraph(days: List<DailyStatistics>, metric: SnoringMetric): StatisticsGraph = when (metric) {
    SnoringMetric.COUNT -> dailyGraph(days, GraphUnit.COUNT) { it.snoring?.count?.toDouble() }
    SnoringMetric.DURATION_PERCENT -> dailyGraph(days, GraphUnit.PERCENT) { it.snoring?.durationPercent }
    SnoringMetric.HOURLY_COUNT -> dailyGraph(days, GraphUnit.HOURLY) { it.snoring?.hourlyCount }
}
