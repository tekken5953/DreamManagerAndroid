package app.sleepmanager.domain.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionControllerTest {
    private val controller = SessionController()

    @Test
    fun repeatedStartIsRejectedUntilSessionFinishes() {
        assertTrue(controller.dispatch(SessionEvent.Start))
        assertFalse(controller.dispatch(SessionEvent.Start))
        assertEquals(SessionState.Recording, controller.state.value)

        assertTrue(controller.dispatch(SessionEvent.Pause))
        assertFalse(controller.dispatch(SessionEvent.Start))
        assertTrue(controller.dispatch(SessionEvent.Resume))

        assertTrue(controller.dispatch(SessionEvent.Stop))
        assertFalse(controller.dispatch(SessionEvent.Stop))
        assertFalse(controller.dispatch(SessionEvent.Start))
        assertTrue(controller.dispatch(SessionEvent.Complete))
        assertEquals(SessionState.Completed, controller.state.value)
        assertTrue(controller.dispatch(SessionEvent.Start))
    }

    @Test
    fun completedResultCanBeDismissed() {
        assertFalse(controller.dispatch(SessionEvent.DismissResult))
        assertTrue(controller.dispatch(SessionEvent.Start))
        assertFalse(controller.dispatch(SessionEvent.DismissResult))
        assertTrue(controller.dispatch(SessionEvent.Stop))
        assertTrue(controller.dispatch(SessionEvent.Complete))
        assertTrue(controller.dispatch(SessionEvent.DismissResult))
        assertEquals(SessionState.Ready, controller.state.value)
    }

    @Test
    fun pausedSessionCanStopAndAnActiveFailureAllowsRetry() {
        assertFalse(controller.dispatch(SessionEvent.Fail))
        assertFalse(controller.dispatch(SessionEvent.Complete))
        assertTrue(controller.dispatch(SessionEvent.Start))
        assertTrue(controller.dispatch(SessionEvent.Pause))
        assertEquals(SessionState.Paused, controller.state.value)
        assertTrue(controller.dispatch(SessionEvent.Stop))
        assertEquals(SessionState.Stopping, controller.state.value)
        assertTrue(controller.dispatch(SessionEvent.Fail))
        assertEquals(SessionState.Error, controller.state.value)
        assertFalse(controller.dispatch(SessionEvent.Complete))
        assertTrue(controller.dispatch(SessionEvent.Start))
    }
}
