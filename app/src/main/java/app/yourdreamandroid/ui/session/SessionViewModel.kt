package app.yourdreamandroid.ui.session

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.service.RecordingService
import app.yourdreamandroid.data.RecordingRepository
import app.yourdreamandroid.data.RecordingStatus
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class SessionViewModel(application: Application) : AndroidViewModel(application) {
    val state = RecordingService.state
    internal val monitor = RecordingService.monitor
    private val repository = RecordingRepository.get(application)
    private val selectedId = MutableStateFlow<String?>(null)
    internal val history = repository.sessions()
        .map { sessions -> sessions.filter { it.status != RecordingStatus.RECORDING } }
        .recordLoad().shareRecords()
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
        else repository.detail(id).map { it?.result() }.recordLoad()
    }.shareRecords()

    private fun <T> Flow<T>.recordLoad(): Flow<RecordLoad<T>> = map<T, RecordLoad<T>> { RecordLoad.Loaded(it) }
        .onStart { emit(RecordLoad.Loading) }.catch { emit(RecordLoad.Failed) }

    private fun <T> Flow<RecordLoad<T>>.shareRecords(): StateFlow<RecordLoad<T>> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordLoad.Loading)
    internal fun start(calibration: Calibration) = RecordingService.start(getApplication(), calibration)
    fun stop() = RecordingService.stop(getApplication())
}
