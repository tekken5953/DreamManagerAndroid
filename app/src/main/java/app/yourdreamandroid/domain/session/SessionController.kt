package app.yourdreamandroid.domain.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Owns session transitions independently of Android and of the screen lifecycle. */
class SessionController {
    private val mutableState = MutableStateFlow(SessionState.Ready)
    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    /** Returns false when the command is not valid in the current state. */
    @Synchronized
    fun dispatch(event: SessionEvent): Boolean {
        val current = mutableState.value
        val next = when (event) {
            SessionEvent.Start -> SessionState.Recording.takeIf { current.canStart }
            SessionEvent.Pause -> SessionState.Paused.takeIf { current == SessionState.Recording }
            SessionEvent.Resume -> SessionState.Recording.takeIf { current == SessionState.Paused }
            SessionEvent.Stop -> SessionState.Stopping.takeIf {
                current == SessionState.Recording || current == SessionState.Paused
            }
            SessionEvent.Complete -> SessionState.Completed.takeIf { current == SessionState.Stopping }
            SessionEvent.Fail -> SessionState.Error.takeUnless { current.canStart }
        } ?: return false

        mutableState.value = next
        return true
    }
}
