package app.yourdreamandroid.ui.session

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.service.RecordingService
import app.yourdreamandroid.data.RecordingRepository
import app.yourdreamandroid.data.RecordingSession
import app.yourdreamandroid.data.RecordingDetail
import app.yourdreamandroid.domain.detection.NoiseType
import app.yourdreamandroid.domain.session.RecordingStatistics
import app.yourdreamandroid.domain.session.TimeSpan
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

internal sealed interface RecordLoad<out T> {
    data object Loading : RecordLoad<Nothing>
    data object Failed : RecordLoad<Nothing>
    data class Loaded<T>(val value: T) : RecordLoad<T>
}

internal data class SessionResult(
    val session: RecordingSession,
    val statistics: RecordingStatistics,
    val unclassifiedCount: Int = 0,
    val gapMs: Long = 0,
)

private fun RecordingDetail.result() = SessionResult(
    session,
    RecordingStatistics.calculate(
        session.validMs,
        events.filter { it.type == NoiseType.SUSPECTED_SNORING.name }.map { TimeSpan(it.startMs, it.endMs) },
        gaps.map { TimeSpan(it.startMs, it.endMs) },
    ),
    events.count { it.type == NoiseType.UNCLASSIFIED.name },
    gaps.sumOf { (it.endMs - it.startMs).coerceAtLeast(0) },
)

internal enum class DeleteStatus { Idle, Deleting, Deleted, Failed }

class SessionViewModel(application: Application) : AndroidViewModel(application) {
    val state = RecordingService.state
    internal val monitor = RecordingService.monitor
    private val repository = RecordingRepository.get(application)
    private val selectedId = MutableStateFlow<String?>(null)
    internal val history = repository.sessions().map { sessions -> sessions.filter { it.status != "RECORDING" } }.loaded()
    internal val completedResult = results(RecordingService.completedSessionId)
    internal val selectedResult = results(selectedId)
    private val mutableDeleteStatus = MutableStateFlow(DeleteStatus.Idle)
    internal val deleteStatus = mutableDeleteStatus.asStateFlow()

    internal fun selectRecord(id: String?) {
        if (selectedId.value == id) return
        selectedId.value = id
        if (mutableDeleteStatus.value != DeleteStatus.Deleting) mutableDeleteStatus.value = DeleteStatus.Idle
    }

    internal fun deleteRecord(id: String) {
        if (selectedId.value != id || mutableDeleteStatus.value == DeleteStatus.Deleting) return
        mutableDeleteStatus.value = DeleteStatus.Deleting
        viewModelScope.launch {
            try {
                check(repository.delete(id) == 1)
                mutableDeleteStatus.value = DeleteStatus.Deleted
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableDeleteStatus.value = DeleteStatus.Failed
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun results(ids: Flow<String?>) = ids.flatMapLatest { id ->
        if (id == null) flowOf<RecordLoad<SessionResult?>>(RecordLoad.Loaded(null))
        else repository.detail(id).map<RecordingDetail?, RecordLoad<SessionResult?>> { RecordLoad.Loaded(it?.result()) }
            .onStart { emit(RecordLoad.Loading) }.catch { emit(RecordLoad.Failed) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecordLoad.Loading)

    private fun <T> Flow<T>.loaded(): StateFlow<RecordLoad<T>> = map<T, RecordLoad<T>> { RecordLoad.Loaded(it) }
        .onStart { emit(RecordLoad.Loading) }.catch { emit(RecordLoad.Failed) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecordLoad.Loading)
    internal fun start(calibration: Calibration) = RecordingService.start(getApplication(), calibration)
    fun stop() = RecordingService.stop(getApplication())
}
