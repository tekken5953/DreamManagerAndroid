package app.sleepmanager.ui.statistics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.sleepmanager.data.RecordingRepository
import app.sleepmanager.data.StatisticsRecords
import app.sleepmanager.domain.session.StatisticsComparison
import app.sleepmanager.domain.session.StatisticsPeriod
import app.sleepmanager.domain.session.StatisticsPeriodType
import app.sleepmanager.ui.session.RecordLoad
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal class StatisticsViewModel(
    private val saved: SavedStateHandle,
    private val records: (StatisticsPeriod, LocalDate, ZoneId) -> Flow<StatisticsRecords>,
    private val now: () -> ZonedDateTime = { ZonedDateTime.now() },
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope) {
    private val initialTime = now()
    private var zone = initialTime.zone
    private val mutableState = MutableStateFlow(restore(initialTime.toLocalDate()))
    val state = mutableState.asStateFlow()
    private var query: Job? = null

    init {
        viewModelScope.launch {
            mutableState.subscriptionCount.map { it > 0 }.distinctUntilChanged().collectLatest { visible ->
                if (!visible) return@collectLatest
                try {
                    while (currentCoroutineContext().isActive) {
                        val time = now()
                        refreshCalendar(time)
                        val midnight = time.toLocalDate().plusDays(1).atStartOfDay(time.zone)
                        delay(Duration.between(time, midnight).toMillis() + 1)
                    }
                } finally {
                    query?.cancel()
                    query = null
                    mutableState.update { it.copy(result = RecordLoad.Loading) }
                }
            }
        }
    }

    fun previous() = changePeriod(state.value.period.previous())

    fun next() {
        val current = state.value
        current.period.next(current.today)?.let(::changePeriod)
    }

    fun selectType(type: StatisticsPeriodType) {
        val current = state.value
        if (type == current.period.type) return
        val anchor = current.selectedDate ?: current.today.takeIf { it in current.period.range }
            ?: current.period.range.start
        changePeriod(StatisticsPeriod.containing(type, anchor))
    }

    fun selectDate(date: LocalDate?) {
        val current = state.value
        if (date != null && (date > current.today || date !in current.period.range)) return
        saved[SELECTED] = date?.toEpochDay()
        mutableState.value = current.copy(selectedDate = date)
    }

    fun selectMetric(metric: SnoringMetric) {
        saved[METRIC] = metric.name
        mutableState.update { it.copy(metric = metric) }
    }

    fun retry() = refreshCalendar(now())

    private fun refreshCalendar(time: ZonedDateTime) {
        val current = state.value
        val today = time.toLocalDate()
        zone = time.zone
        val period = if (current.today in current.period.range || current.period.range.start > today) {
            StatisticsPeriod.containing(current.period.type, today)
        } else current.period
        changePeriod(period, today)
    }

    private fun changePeriod(period: StatisticsPeriod, today: LocalDate = state.value.today) {
        val current = state.value
        val selected = current.selectedDate?.takeIf { current.period == period && it <= today }
        saved[TYPE] = period.type.name
        // 현재 기간은 복원 시점의 현지 날짜를 따라간다.
        saved[START] = period.range.start.toEpochDay().takeUnless { today in period.range }
        saved[SELECTED] = selected?.toEpochDay()
        query?.cancel()
        mutableState.value = current.copy(
            period = period, today = today, selectedDate = selected, result = RecordLoad.Loading,
        )
        if (mutableState.subscriptionCount.value == 0) return
        query = observeRecords(period, today, zone)
    }

    private fun observeRecords(period: StatisticsPeriod, today: LocalDate, zone: ZoneId) = viewModelScope.launch {
        flow { emitAll(records(period, today, zone)) }
            .map<StatisticsRecords, RecordLoad<StatisticsComparison>> { data ->
                RecordLoad.Loaded(StatisticsComparison.calculate(period, today, data.sessions, data.events, zone))
            }
            .flowOn(Dispatchers.Default)
            .catch { error ->
                if (error !is Exception || error is CancellationException) throw error
                emit(RecordLoad.Failed)
            }
            .collect { result ->
                ensureActive()
                mutableState.update { it.copy(result = result) }
            }
    }

    private fun restore(today: LocalDate): StatisticsUiState {
        val type = StatisticsPeriodType.entries.find { it.name == saved.get<String>(TYPE) }
            ?: StatisticsPeriodType.WEEK
        val start = saved.get<Long>(START)?.let(LocalDate::ofEpochDay)?.coerceAtMost(today) ?: today
        val period = StatisticsPeriod.containing(type, start)
        val selected = saved.get<Long>(SELECTED)?.let(LocalDate::ofEpochDay)
            ?.takeIf { it in period.range && it <= today }
        val metric = SnoringMetric.entries.find { it.name == saved.get<String>(METRIC) } ?: SnoringMetric.COUNT
        return StatisticsUiState(period, today, selected, metric)
    }

    companion object {
        private const val TYPE = "statistics.type"
        private const val START = "statistics.start"
        private const val SELECTED = "statistics.selected"
        private const val METRIC = "statistics.metric"

        fun factory(repository: RecordingRepository) = viewModelFactory {
            initializer { StatisticsViewModel(createSavedStateHandle(), repository::statisticsRecords) }
        }
    }
}
