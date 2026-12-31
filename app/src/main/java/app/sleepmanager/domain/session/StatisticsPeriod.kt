package app.sleepmanager.domain.session

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

internal enum class StatisticsPeriodType { WEEK, MONTH }

internal data class StatisticsDateRange(
    val start: LocalDate,
    val endExclusive: LocalDate,
) {
    init {
        require(start < endExclusive)
    }

    operator fun contains(date: LocalDate): Boolean = date >= start && date < endExclusive

    fun dates(): List<LocalDate> =
        generateSequence(start) { it.plusDays(1) }.takeWhile { it in this }.toList()

    fun epochRange(zone: ZoneId): TimeSpan = TimeSpan(
        start.atStartOfDay(zone).toInstant().toEpochMilli(),
        endExclusive.atStartOfDay(zone).toInstant().toEpochMilli(),
    )
}

@ConsistentCopyVisibility
internal data class StatisticsPeriod private constructor(
    val type: StatisticsPeriodType,
    val range: StatisticsDateRange,
) {
    fun previous(): StatisticsPeriod = containing(type, range.start.minusDays(1))

    fun next(today: LocalDate): StatisticsPeriod? =
        range.endExclusive.takeIf { it <= today }?.let { containing(type, it) }

    fun comparisonRange(today: LocalDate): StatisticsDateRange {
        require(range.start <= today)
        val previous = previous().range
        if (today >= range.endExclusive) return previous
        val days = today.toEpochDay() - range.start.toEpochDay() + 1
        return StatisticsDateRange(
            previous.start,
            minOf(previous.endExclusive, previous.start.plusDays(days)),
        )
    }

    companion object {
        fun containing(type: StatisticsPeriodType, date: LocalDate): StatisticsPeriod {
            val start = when (type) {
                StatisticsPeriodType.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                StatisticsPeriodType.MONTH -> date.withDayOfMonth(1)
            }
            val end = when (type) {
                StatisticsPeriodType.WEEK -> start.plusWeeks(1)
                StatisticsPeriodType.MONTH -> start.plusMonths(1)
            }
            return StatisticsPeriod(type, StatisticsDateRange(start, end))
        }
    }
}

internal const val MIN_STATISTICS_VALID_MS = 3_600_000L

internal data class StatisticsSession(
    val id: String,
    val startedAtMs: Long,
    val validMs: Long,
    val completed: Boolean, // 저장 상태가 COMPLETED인 경우에만 true.
    val speechAnalysisEnabled: Boolean? = null,
    val elapsedMs: Long = 0,
    val gaps: List<TimeSpan> = emptyList(), // 경과 시간이 없는 이전 기록의 종료 경계 복원용
)

internal enum class StatisticsDayStatus { FUTURE, NO_RECORDING, SHORT_ONLY, OTHER_EXCLUDED, INCLUDED }

internal data class StatisticsDay(
    val date: LocalDate,
    val status: StatisticsDayStatus,
    val included: List<StatisticsSession>,
    val shortCompleted: List<StatisticsSession>,
    val otherExcluded: List<StatisticsSession>,
)

internal object StatisticsSessionSelection {
    fun select(
        range: StatisticsDateRange,
        sessions: List<StatisticsSession>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<StatisticsDay> {
        val byDate = sessions.groupBy {
            Instant.ofEpochMilli(it.startedAtMs).atZone(zone).toLocalDate()
        }
        return range.dates().map { date ->
            val records = if (date <= today) byDate[date].orEmpty() else emptyList()
            val (completed, other) = records.partition { it.completed }
            val (included, short) = completed.partition { it.validMs >= MIN_STATISTICS_VALID_MS }
            val status = when {
                date > today -> StatisticsDayStatus.FUTURE
                included.isNotEmpty() -> StatisticsDayStatus.INCLUDED
                other.isNotEmpty() -> StatisticsDayStatus.OTHER_EXCLUDED
                short.isNotEmpty() -> StatisticsDayStatus.SHORT_ONLY
                else -> StatisticsDayStatus.NO_RECORDING
            }
            StatisticsDay(date, status, included, short, other)
        }
    }
}
