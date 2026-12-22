package app.yourdreamandroid.ui.session

import androidx.lifecycle.ViewModel
import app.yourdreamandroid.domain.session.SessionController
import app.yourdreamandroid.domain.session.SessionEvent

class SessionViewModel : ViewModel() {
    // Temporary owner until the recording service owns the controller.
    private val controller = SessionController()
    val state = controller.state

    fun start() {
        controller.dispatch(SessionEvent.Start)
    }
}
