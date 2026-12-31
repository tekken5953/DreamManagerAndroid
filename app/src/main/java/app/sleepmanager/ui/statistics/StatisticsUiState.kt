package app.sleepmanager.ui.statistics

import app.sleepmanager.domain.session.StatisticsComparison
import app.sleepmanager.domain.session.StatisticsPeriod
import app.sleepmanager.ui.session.RecordLoad
import java.time.LocalDate

internal enum class SnoringMetric { COUNT, DURATION_PERCENT, HOURLY_COUNT }

internal enum class StatisticsEmptyReason { NO_RECORDINGS, SHORT_ONLY, OTHER_EXCLUDED }

internal data class StatisticsUiState(
    val period: StatisticsPeriod,
    val today: LocalDate,
    val selectedDate: LocalDate? = null,
    val metric: SnoringMetric = SnoringMetric.COUNT,
    val result: RecordLoad<StatisticsComparison> = RecordLoad.Loading,
) {
    val canGoNext get() = period.next(today) != null
    val comparisonRange get() = period.comparisonRange(today)
    val comparison get() = (result as? RecordLoad.Loaded)?.value
    val selectedDay get() = comparison?.current?.days?.find { it.day.date == selectedDate }

    val emptyReason: StatisticsEmptyReason?
        get() {
            val current = comparison?.current ?: return null
            return when {
                current.validDays > 0 -> null
                current.days.any { it.day.otherExcluded.isNotEmpty() } -> StatisticsEmptyReason.OTHER_EXCLUDED
                current.shortCompletedCount > 0 -> StatisticsEmptyReason.SHORT_ONLY
                else -> StatisticsEmptyReason.NO_RECORDINGS
            }
        }
}
