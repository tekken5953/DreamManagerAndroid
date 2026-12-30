package app.sleepmanager.domain.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 화면과 안드로이드 생명주기와 독립적으로 세션 상태를 전환한다. */
class SessionController {
    private val mutableState = MutableStateFlow(SessionState.Ready)
    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    /** 현재 상태에서 허용되지 않는 요청이면 상태를 바꾸지 않고 false를 반환한다. */
    @Synchronized
    fun dispatch(event: SessionEvent): Boolean {
        // 상태 확인과 갱신을 한 번에 처리해 중복 시작·종료 요청을 막는다.
        val current = mutableState.value
        val next = when (event) {
            SessionEvent.Start -> SessionState.Recording.takeIf { current.canStart }
            SessionEvent.Pause -> SessionState.Paused.takeIf { current == SessionState.Recording }
            SessionEvent.Resume -> SessionState.Recording.takeIf { current == SessionState.Paused }
            SessionEvent.Stop -> SessionState.Stopping.takeIf {
                current == SessionState.Recording || current == SessionState.Paused
            }
            SessionEvent.Complete -> SessionState.Completed.takeIf { current == SessionState.Stopping }
            SessionEvent.DismissResult -> SessionState.Ready.takeIf { current == SessionState.Completed }
            SessionEvent.Fail -> SessionState.Error.takeUnless { current.canStart }
        } ?: return false

        mutableState.value = next
        return true
    }
}
