package app.sleepmanager.domain.session

import app.sleepmanager.domain.detection.NoiseType
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

internal data class StatisticsEvent(val sessionId: String, val type: NoiseType, val span: TimeSpan)

internal data class DetectionTotals(val count: Int, val durationMs: Long, val validMs: Long) {
    init {
        require(validMs > 0)
    }

    val hourlyCount: Double get() = count * TimeUnit.HOURS.toMillis(1).toDouble() / validMs
    val durationPercent: Double get() = durationMs * 100.0 / validMs

    operator fun plus(other: DetectionTotals) = DetectionTotals(
        count + other.count, durationMs + other.durationMs, validMs + other.validMs,
    )

    operator fun minus(previous: DetectionTotals) = DetectionChange(
        count - previous.count,
        hourlyCount - previous.hourlyCount,
        durationPercent - previous.durationPercent,
    )
}

internal data class DetectionChange(
    val count: Int,
    val hourlyCount: Double,
    val percentagePoints: Double,
)

// 분석 대상이 없는 유형은 null, 분석했지만 감지가 없는 유형은 0건이다.
internal data class DailyStatistics(
    val day: StatisticsDay,
    val snoring: DetectionTotals?,
    val sleepTalking: DetectionTotals?,
    val unclassifiedCount: Int?,
) {
    val validMs: Long get() = day.included.sumOf { it.validMs }
}

internal class PeriodStatistics(val days: List<DailyStatistics>) {
    val validDays = days.count { it.day.included.isNotEmpty() }
    val speechDays = days.count { it.sleepTalking != null }
    val shortCompletedCount = days.sumOf { it.day.shortCompleted.size }
    val snoring = days.mapNotNull { it.snoring }.reduceOrNull(DetectionTotals::plus)
    val sleepTalking = days.mapNotNull { it.sleepTalking }.reduceOrNull(DetectionTotals::plus)
    val unclassifiedCount = days.mapNotNull { it.unclassifiedCount }.reduceOrNull(Int::plus)
    val validMs = days.sumOf { it.validMs }
    val averageDailyValidMs = if (validDays > 0) validMs.toDouble() / validDays else null
}

internal class StatisticsComparison private constructor(
    val current: PeriodStatistics,
    val previous: PeriodStatistics,
) {
    val snoringChange = previous.snoring?.let { current.snoring?.minus(it) }
    val sleepTalkingChange = previous.sleepTalking?.let { current.sleepTalking?.minus(it) }
    val unclassifiedChange = previous.unclassifiedCount?.let { current.unclassifiedCount?.minus(it) }

    companion object {
        fun calculate(
            period: StatisticsPeriod,
            today: LocalDate,
            sessions: List<StatisticsSession>,
            events: List<StatisticsEvent>,
            zone: ZoneId = ZoneId.systemDefault(),
        ): StatisticsComparison {
            val bySession = events.groupBy { it.sessionId }
            fun summarize(range: StatisticsDateRange): PeriodStatistics {
                val days = StatisticsSessionSelection.select(range, sessions, today, zone)
                return PeriodStatistics(days.map { summarizeDay(it, bySession) })
            }
            return StatisticsComparison(summarize(period.range), summarize(period.comparisonRange(today)))
        }

        private fun summarizeDay(
            day: StatisticsDay,
            bySession: Map<String, List<StatisticsEvent>>,
        ): DailyStatistics {
            if (day.included.isEmpty()) return DailyStatistics(day, null, null, null)
            var snoring: DetectionTotals? = null
            var speech: DetectionTotals? = null
            var unclassified = 0
            for (session in day.included) {
                val events = bySession[session.id].orEmpty().groupBy({ it.type }, { it.span })
                val limit = RecordingStatistics.eventLimit(session)
                fun spans(type: NoiseType) = RecordingStatistics.eventsInSession(events[type].orEmpty(), limit)
                fun totals(type: NoiseType): DetectionTotals {
                    val spans = spans(type)
                    return DetectionTotals(spans.size, RecordingStatistics.unionDuration(spans), session.validMs)
                }

                val snores = totals(NoiseType.SUSPECTED_SNORING)
                snoring = snoring?.plus(snores) ?: snores
                val speechType = NoiseType.SUSPECTED_SLEEP_TALKING
                if (session.speechAnalysisEnabled == true || speechType in events) {
                    val detections = totals(speechType)
                    speech = speech?.plus(detections) ?: detections
                }
                unclassified += spans(NoiseType.UNCLASSIFIED).size
            }
            return DailyStatistics(day, snoring, speech, unclassified)
        }
    }
}
