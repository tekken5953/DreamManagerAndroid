package app.sleepmanager.ui.session

import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.session.PlaybackStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 메인 스레드에서 시작 요청과 경고 응답을 처리한다. */
internal class RecordingStart(
    private val canStart: () -> Boolean,
    private val musicActive: () -> Boolean?,
    private val start: (Calibration, PlaybackStatus) -> Unit,
) {
    private val pending = MutableStateFlow<Calibration?>(null)
    val warning = pending.asStateFlow()

    fun request(calibration: Calibration): Boolean {
        if (!canStart() || pending.value != null) return false
        val playing = try {
            musicActive()
        } catch (_: RuntimeException) {
            null
        }
        if (playing == true) {
            pending.value = calibration
            return false
        }
        start(calibration, if (playing == null) PlaybackStatus.UNAVAILABLE else PlaybackStatus.INACTIVE)
        return true
    }

    fun confirm(): Boolean {
        val calibration = pending.value ?: return false
        pending.value = null
        if (!canStart()) return false
        start(calibration, PlaybackStatus.ACTIVE)
        return true
    }

    fun cancel() {
        pending.value = null
    }
}
