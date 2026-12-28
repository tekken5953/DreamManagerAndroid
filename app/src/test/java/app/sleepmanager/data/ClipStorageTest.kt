package app.sleepmanager.data

import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class ClipStorageTest {
    private fun clip(id: String, bytes: Long) = RecordingClip(id, 0, 100, 0, 200, "$id.m4a", bytes, 0)

    @Test fun expiresAtThirtyDaysFromSessionEnd() {
        val now = TimeUnit.DAYS.toMillis(31)
        val boundary = TimeUnit.DAYS.toMillis(1)
        val sessions = listOf(ClipSession("old", boundary), ClipSession("new", boundary + 1))
        assertEquals(setOf("old"), expiredClipSessions(sessions, now))
    }

    @Test fun capacityIncludesTemporaryBytesAndProtectsActiveSession() {
        val sessions = listOf(ClipSession("second", 2), ClipSession("first", 1))
        val first = clip("first", 100)
        val second = clip("second", 200)
        val rows = listOf(clip("active", 900), second, first)
        assertTrue(clipsToEvict(sessions, rows, CLIP_BUDGET).isEmpty())
        assertEquals(listOf(first), clipsToEvict(sessions, rows, CLIP_BUDGET + 100))
        assertEquals(listOf(first, second), clipsToEvict(sessions, rows, CLIP_BUDGET + 101))
        assertTrue(runCatching { clipsToEvict(sessions, rows, CLIP_BUDGET + 301) }.isFailure)
    }
}
