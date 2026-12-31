package app.sleepmanager.ui.statistics

import androidx.lifecycle.SavedStateHandle
import app.sleepmanager.data.StatisticsRecords
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.StatisticsEvent
import app.sleepmanager.domain.session.StatisticsPeriod
import app.sleepmanager.domain.session.StatisticsPeriodType
import app.sleepmanager.domain.session.StatisticsSession
import app.sleepmanager.domain.session.TimeSpan
import app.sleepmanager.ui.session.RecordLoad
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class StatisticsViewModelTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val today = LocalDate.parse("2027-01-01")
    private var time = today.atTime(12, 0).atZone(zone)
    private val empty = StatisticsRecords(emptyList(), emptyList())
    private val session = StatisticsSession("a", today.atStartOfDay(zone).toInstant().toEpochMilli(),
        3_600_000, completed = true)
    private val event = StatisticsEvent("a", NoiseType.SUSPECTED_SNORING, TimeSpan(0, 1000))
    private val data = MutableStateFlow(StatisticsRecords(listOf(session), listOf(event)))

    @Test fun selectionAndMetricKeepTotalsAndAvoidNewQueries() = testModel {
        val calls = AtomicInteger()
        val model = observe { _, _, _ ->
            calls.incrementAndGet()
            data
        }
        val initial = model.loaded()
        assertEquals(StatisticsPeriodType.WEEK, initial.period.type)
        assertFalse(initial.canGoNext)
        model.next()
        model.selectDate(today)
        model.selectMetric(SnoringMetric.HOURLY_COUNT)
        model.selectDate(today.plusDays(1))
        model.selectDate(today.minusWeeks(1))
        val selected = model.state.value
        assertEquals(today, selected.selectedDate)
        assertEquals(1, selected.selectedDay!!.snoring!!.count)
        assertSame(initial.comparison, selected.comparison)
        assertEquals(SnoringMetric.HOURLY_COUNT, selected.metric)
        model.selectDate(null)
        assertNull(model.state.value.selectedDay)
        assertEquals(1, calls.get())
    }

    @Test fun tabUsesSelectedDayTodayOrHistoricalStart() = testModel {
        val model = observe()
        model.loaded()
        model.selectDate(today.minusDays(1))
        model.selectMetric(SnoringMetric.DURATION_PERCENT)
        model.selectType(StatisticsPeriodType.MONTH)
        val december = model.loaded()
        assertEquals(LocalDate.parse("2026-12-01"), december.period.range.start)
        assertNull(december.selectedDate)
        assertEquals(SnoringMetric.DURATION_PERCENT, december.metric)
        model.selectType(StatisticsPeriodType.WEEK)
        assertEquals(LocalDate.parse("2026-11-30"), model.loaded().period.range.start)
        model.selectType(StatisticsPeriodType.MONTH)
        model.next()
        model.next()
        assertEquals(today, model.loaded().period.range.start)
        model.selectType(StatisticsPeriodType.WEEK)
        model.selectType(StatisticsPeriodType.MONTH)
        assertEquals(today, model.loaded().period.range.start)
    }

    @Test fun fastNavigationCancelsOldQueryAndIgnoresStaleResults() = testModel {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val initial = StatisticsPeriod.containing(StatisticsPeriodType.WEEK, today)
        val model = observe { period, _, _ ->
            if (period == initial) flow {
                started.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            } else flowOf(empty)
        }
        started.await()
        model.previous()
        model.previous()
        cancelled.await()
        val state = model.loaded()
        assertEquals(initial.previous().previous(), state.period)
        assertEquals(state.period.range.start, state.comparison!!.current.days.first().day.date)
        assertEquals(StatisticsEmptyReason.NO_RECORDINGS, state.emptyReason)
    }

    @Test fun failureRetriesSamePeriodAndPreservesSelection() = testModel {
        val attempts = AtomicInteger()
        val model = observe { _, _, _ ->
            if (attempts.incrementAndGet() == 1) error("Read failed")
            data
        }
        model.state.first { it.result == RecordLoad.Failed }
        model.selectDate(today)
        model.retry()
        assertEquals(RecordLoad.Loading, model.state.value.result)
        assertEquals(today, model.loaded().selectedDay!!.day.date)
        assertEquals(2, attempts.get())
    }

    @Test fun deletingRecordsUpdatesSelectedDayAndEmptyReasons() = testModel {
        val second = session.copy(id = "b")
        data.value = StatisticsRecords(listOf(session, second), listOf(event))
        val model = observe()
        model.selectDate(today)
        assertEquals(2, model.loaded().selectedDay!!.day.included.size)
        data.value = StatisticsRecords(listOf(second), emptyList())
        val zero = model.state.first { it.selectedDay?.snoring?.count == 0 }
        assertEquals("b", zero.selectedDay!!.day.included.single().id)
        assertNull(zero.emptyReason)
        data.value = empty
        val removed = model.state.first { it.emptyReason == StatisticsEmptyReason.NO_RECORDINGS }
        assertTrue(removed.selectedDay!!.day.included.isEmpty())
        data.value = StatisticsRecords(listOf(second.copy(validMs = 1)), emptyList())
        model.state.first { it.emptyReason == StatisticsEmptyReason.SHORT_ONLY }
        data.value = StatisticsRecords(listOf(second.copy(completed = false)), emptyList())
        model.state.first { it.emptyReason == StatisticsEmptyReason.OTHER_EXCLUDED }
    }

    @Test fun restoresPeriodDateAndMetricWithFreshRecords() = testModel {
        val saved = SavedStateHandle()
        val model = observe(saved)
        model.loaded()
        model.selectType(StatisticsPeriodType.MONTH)
        model.previous()
        model.selectDate(today.minusDays(1))
        model.selectMetric(SnoringMetric.HOURLY_COUNT)
        val prior = model.loaded()
        val copy = SavedStateHandle(saved.keys().associateWith { saved.get<Any?>(it) })
        time = time.plusMonths(1)
        val restored = observe(copy).loaded()
        assertEquals(prior.period, restored.period)
        assertEquals(prior.selectedDate, restored.selectedDate)
        assertEquals(prior.metric, restored.metric)
        assertEquals(time.toLocalDate(), restored.today)
    }

    @Test fun resubscriptionRefreshesCalendarAndStopsInactiveQuery() = testModel {
        val model = model()
        val observer = launch { model.state.collect() }
        model.loaded()
        model.selectDate(today)
        observer.cancelAndJoin()
        data.subscriptionCount.first { it == 0 }
        time = time.plusDays(3)
        val updated = model.state.first { it.today == time.toLocalDate() && it.comparison != null }
        assertEquals(time.toLocalDate(), updated.period.range.start)
        assertNull(updated.selectedDate)
        assertEquals(1, updated.comparison!!.previous.days.size)
    }

    @Test fun midnightWhileVisibleExtendsComparisonAndKeepsSelectionWithinWeek() = testModel {
        val midnight = today.plusDays(1).atStartOfDay(zone)
        var clock = time
        val model = StatisticsViewModel(SavedStateHandle(), { _, _, _ -> data }, now = {
            clock.also { clock = midnight }
        }, scope = this)
        clock = midnight.minusNanos(1)
        model.selectDate(today)
        val refreshed = model.state.first { it.today == today.plusDays(1) && it.comparison != null }
        assertEquals(today, refreshed.selectedDate)
        assertEquals(1, refreshed.selectedDay!!.snoring!!.count)
        assertEquals(6, refreshed.comparison!!.previous.days.size)
    }

    @Test fun historicalPeriodStaysFixedWhenLocalTimeZoneChanges() = testModel {
        val monday = LocalDate.parse("2026-12-21")
        val start = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        data.value = StatisticsRecords(listOf(session.copy(startedAtMs = start)), listOf(event))
        val model = model()
        val observer = launch { model.state.collect() }
        model.loaded()
        model.previous()
        val past = model.loaded().period
        model.selectDate(past.range.start)
        assertEquals(1, model.state.value.selectedDay!!.snoring!!.count)
        observer.cancelAndJoin()
        data.subscriptionCount.first { it == 0 }
        time = time.withZoneSameInstant(ZoneId.of("America/Los_Angeles"))
        val refreshed = model.state.first { it.today == time.toLocalDate() && it.comparison != null }
        assertEquals(past, refreshed.period)
        assertEquals(past.range.start, refreshed.selectedDate)
        assertEquals(StatisticsEmptyReason.NO_RECORDINGS, refreshed.emptyReason)
    }

    private fun testModel(block: suspend CoroutineScope.() -> Unit) = runBlocking {
        withTimeout(5000) {
            try {
                block()
            } finally {
                coroutineContext.cancelChildren()
            }
        }
    }

    private fun CoroutineScope.model(
        saved: SavedStateHandle = SavedStateHandle(),
        records: (StatisticsPeriod, LocalDate, ZoneId) -> Flow<StatisticsRecords> = { _, _, _ -> data },
    ) = StatisticsViewModel(saved, records, { time }, this)

    private fun CoroutineScope.observe(
        saved: SavedStateHandle = SavedStateHandle(),
        records: (StatisticsPeriod, LocalDate, ZoneId) -> Flow<StatisticsRecords> = { _, _, _ -> data },
    ) = model(saved, records).also { model -> launch { model.state.collect() } }

    private suspend fun StatisticsViewModel.loaded() = state.first { it.comparison != null }
}
