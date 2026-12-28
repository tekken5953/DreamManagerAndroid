package app.sleepmanager.ui.session

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class ClipConsentTest {
    @Test fun asksUntilExplicitChoiceAndRestoresBothChoices() = runBlocking {
        for (enabled in listOf(false, true)) {
            var stored: Boolean? = null
            val gate = ClipConsent { stored = it }
            assertFalse(gate.allowStart())
            gate.load { stored }
            assertFalse(gate.allowStart())
            assertEquals(ClipDialog.FIRST_START, gate.state.value.dialog)
            gate.dismiss()
            assertNull(stored)
            assertFalse(gate.allowStart())
            gate.choose(enabled)
            assertEquals(ClipDialog.CONTINUE_START, gate.state.value.dialog)
            assertEquals(enabled, gate.state.value.enabled)
            val reopened = ClipConsent { stored = it }
            reopened.load { stored }
            assertTrue(reopened.allowStart())
            assertEquals(enabled, reopened.state.value.enabled)
            reopened.settings()
            reopened.choose(!enabled)
            assertNull(reopened.state.value.dialog)
            assertEquals(!enabled, stored)
        }
    }

    @Test fun failedConsentNeverEnablesStorage() = runBlocking {
        val gate = ClipConsent { throw IOException() }
        gate.load { throw IOException() }
        assertFalse(gate.allowStart())
        gate.choose(true)
        assertTrue(gate.state.value.failed)
        assertNull(gate.state.value.enabled)
        assertEquals(ClipDialog.FIRST_START, gate.state.value.dialog)
        gate.choose(false)
        assertEquals(ClipDialog.CONTINUE_START, gate.state.value.dialog)
        assertNull(gate.state.value.enabled)
    }
}
