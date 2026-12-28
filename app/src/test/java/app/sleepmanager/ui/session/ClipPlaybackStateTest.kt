package app.sleepmanager.ui.session

import org.junit.Assert.assertEquals
import org.junit.Test

class ClipPlaybackStateTest {
    @Test fun recordingOrDeletionBlocksPlayback() {
        assertEquals(ClipAction.BLOCKED, ClipPlaybackState().actionFor("a", false))
        assertEquals(ClipAction.BLOCKED, ClipPlaybackState(deleting = "b").actionFor("a", true))
    }

    @Test fun togglesCurrentClipAndSwitchesToAnother() {
        val playing = ClipPlaybackState(name = "a", playing = true)
        assertEquals(ClipAction.PAUSE, playing.actionFor("a", true))
        assertEquals(ClipAction.RESUME, playing.copy(playing = false).actionFor("a", true))
        assertEquals(ClipAction.OPEN, playing.actionFor("b", true))
        assertEquals(ClipAction.OPEN, ClipPlaybackState(failed = true).actionFor("a", true))
    }
}
