package app.sleepmanager.ui.session

import android.app.Application
import android.media.AudioManager
import androidx.lifecycle.AndroidViewModel
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.service.RecordingService
import app.sleepmanager.data.RecordingRepository
import app.sleepmanager.data.RecordingStatus
import app.sleepmanager.data.ClipPreferences
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class SessionViewModel(application: Application) : AndroidViewModel(application) {
    val state = RecordingService.state
    internal val monitor = RecordingService.monitor
    private val repository = RecordingRepository.get(application)
    internal val clipPlayback = ClipPlayback(application, viewModelScope, requireNotNull(repository.clipStorage)) {
        state.value.canStart
    }
    private val preferences = ClipPreferences.get(application)
    private val consent = ClipConsent(preferences::save)
    internal val clipChoice = consent.state

    init {
        viewModelScope.launch { consent.load(preferences::read) }
        viewModelScope.launch { state.collect { if (!it.canStart) clipPlayback.stop() } }
    }

    internal fun openClipSettings() = consent.settings()
    internal fun dismissClipDialog() = consent.dismiss()
    internal fun chooseClips(enabled: Boolean) {
        viewModelScope.launch { consent.choose(enabled) }
    }

    internal fun requestRecording(calibration: Calibration): Boolean =
        consent.allowStart() && start(calibration)

    internal fun continueRecording(calibration: Calibration): Boolean {
        if (clipChoice.value.dialog != ClipDialog.CONTINUE_START) return false
        consent.dismiss()
        return start(calibration)
    }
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
        clipPlayback.stop()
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
        else repository.detail(id).map { detail ->
            detail?.let {
                val storage = requireNotNull(repository.clipStorage)
                it.copy(clips = it.clips.filter { clip -> storage.playableFile(clip) != null }).result()
            }
        }.flowOn(kotlinx.coroutines.Dispatchers.IO).recordLoad()
    }.shareRecords()

    private fun <T> Flow<T>.recordLoad(): Flow<RecordLoad<T>> = map<T, RecordLoad<T>> { RecordLoad.Loaded(it) }
        .onStart { emit(RecordLoad.Loading) }.catch { emit(RecordLoad.Failed) }

    private fun <T> Flow<RecordLoad<T>>.shareRecords(): StateFlow<RecordLoad<T>> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordLoad.Loading)
    private val recordingStart = RecordingStart(
        canStart = { state.value.canStart },
        musicActive = { application.getSystemService(AudioManager::class.java)?.isMusicActive },
        start = { calibration, playback ->
            clipPlayback.stop()
            RecordingService.start(application, calibration, playback, clipChoice.value.enabled == true)
        },
    )
    internal val startWarning = recordingStart.warning
    internal fun start(calibration: Calibration) = recordingStart.request(calibration)
    internal fun confirmStart() = recordingStart.confirm()
    internal fun cancelStart() = recordingStart.cancel()
    fun stop() = RecordingService.stop(getApplication())

    override fun onCleared() {
        clipPlayback.stop()
        super.onCleared()
    }
}
