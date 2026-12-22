package app.yourdreamandroid.ui.session

import androidx.lifecycle.ViewModel
import app.yourdreamandroid.domain.session.SessionController
import app.yourdreamandroid.domain.session.SessionEvent

class SessionViewModel : ViewModel() {
    // 녹음 서비스가 세션 제어를 맡기 전까지는 ViewModel이 상태를 관리한다.
    private val controller = SessionController()
    val state = controller.state

    fun start() {
        controller.dispatch(SessionEvent.Start)
    }
}
