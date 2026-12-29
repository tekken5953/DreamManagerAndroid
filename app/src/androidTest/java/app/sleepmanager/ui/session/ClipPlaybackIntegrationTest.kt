package app.sleepmanager.ui.session

import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import app.sleepmanager.R
import app.sleepmanager.audio.NoiseClip
import app.sleepmanager.data.*
import app.sleepmanager.domain.detection.ClassifiedNoise
import app.sleepmanager.domain.detection.FrameSpan
import app.sleepmanager.domain.session.PlaybackStatus
import app.sleepmanager.domain.session.RecordingMonitor
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.service.ClipWriter
import app.sleepmanager.ui.theme.SleepManagerTheme
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ClipPlaybackIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>(
        effectContext = StandardTestDispatcher(),
    )

    @Test fun storedClipsCanBeFilteredPlayedAndDeletedWithoutChangingStatistics() {
        verifyPlayback(historyDetail = false)
    }

    @Test fun historyClipReturnsToPlayAfterCompletionAndSupportsConfirmedDeletion() {
        verifyPlayback(historyDetail = true)
    }

    private fun verifyPlayback(historyDetail: Boolean) {
        val context = compose.activity.applicationContext
        val directory = File(context.noBackupFilesDir, "test-playback-${UUID.randomUUID()}")
        val db = Room.inMemoryDatabaseBuilder(context, RecordingDatabase::class.java).build()
        val storage = ClipStorage(db, directory)
        val repository = RecordingRepository(db, clipStorage = storage)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var playbackRef: ClipPlayback? = null
        lateinit var playback: ClipPlayback
        try {
            runBlocking {
                repository.start(RecordingSession("playback", "", System.currentTimeMillis(),
                    p90Dbfs = -40.0, inputRoute = "mic", speechAnalysisEnabled = true,
                    clipsEnabled = true, playbackAtStart = PlaybackStatus.ACTIVE))
                val writer = ClipWriter(this, storage, "playback")
                for ((index, type) in listOf("SUSPECTED_SNORING", "SUSPECTED_SLEEP_TALKING").withIndex()) {
                    val start = index * 100L
                    val span = FrameSpan(start, start + 60)
                    val noise = ClassifiedNoise(span, -20.0, "test", if (index == 0) 0.8f else 0.1f,
                        if (index == 1) 0.8f else 0.1f)
                    repository.save(RecordingEvent("playback", start * 100, (start + 60) * 100,
                        type, -20.0, "test", 0.8f), 20_000, 20_000)
                    writer.offer(NoiseClip(noise, span, ShortArray(96_000)))
                }
                assertEquals(0, writer.finish())
                repository.finish("playback", 20_000, 20_000, System.currentTimeMillis(), true)
            }
            val initial = runBlocking { requireNotNull(repository.detail("playback").first()).result() }
            assertEquals(2, initial.clips.size)
            compose.runOnIdle { playback = ClipPlayback(context, scope, storage) { true }; playbackRef = playback }
            val results = repository.detail("playback").map { requireNotNull(it).result() }
            compose.setContent {
                val result by results.collectAsState(initial)
                SleepManagerTheme {
                    if (historyDetail) {
                        RecordingHistoryScreen(RecordLoad.Loaded(listOf(result.session)), result.session.id,
                            RecordLoad.Loaded(result), {}, {}, clips = { ClipPanel(it, playback) })
                    } else {
                        RecordingScreen(SessionState.Completed, RecordingMonitor(), null, {}, {}, {},
                            RecordLoad.Loaded(result), clips = { ClipPanel(it, playback) })
                    }
                }
            }
            compose.onNodeWithText("다시 듣기 2개").performScrollTo().assertExists()
            val totalSize = context.getString(R.string.clip_total_size, Formatter.formatFileSize(context, initial.totalClipBytes))
            compose.onNodeWithText(totalSize).assertExists()
            compose.onNodeWithText("녹음 시작 시 미디어가 재생 중이었습니다.", substring = true).assertExists()
            compose.onNodeWithText("코골이 의심 #01").performScrollTo().assertIsDisplayed()
            compose.onNode(hasText("전체") and hasClickAction()).performScrollTo().assertIsDisplayed()
            for (label in listOf("미분류", "코골이", "잠꼬대")) {
                compose.onNode(hasText(label) and hasClickAction()).assertIsDisplayed()
            }
            compose.onNode(hasText("미분류") and hasClickAction()).performClick()
            compose.onNodeWithText("다시 듣기 0개").assertExists()
            compose.onNode(hasText("잠꼬대") and hasClickAction()).performScrollTo().performClick()
            compose.onNodeWithText("다시 듣기 1개").assertExists()
            compose.onNodeWithText("코골이 의심 #01").assertDoesNotExist()
            compose.onNodeWithText("잠꼬대 의심 #01").performScrollTo().assertExists()
            compose.onNodeWithText(totalSize).assertExists()
            fun control(label: String) = compose.onNodeWithContentDescription(label)
            control("재생").performScrollTo().performClick()
            compose.waitUntil(5000) { playback.state.value.playing }
            control("일시정지").performScrollTo().performClick()
            compose.runOnIdle {
                assertFalse(playback.state.value.playing)
                assertTrue(playback.state.value.duration > 0)
                playback.seek(1000)
                assertEquals(1000, playback.state.value.position)
            }
            control("재생").performScrollTo().performClick()
            compose.waitUntil(5000) { playback.state.value.playing }
            control("일시정지").assertExists()
            compose.waitUntil(10_000) { playback.state.value.name == null }
            assertFalse(playback.state.value.failed)
            control("재생").assertExists()
            compose.onNodeWithContentDescription("클립 삭제").performScrollTo().performClick()
            compose.onNodeWithText("취소").performClick()
            compose.onNodeWithText("잠꼬대 의심 #01").assertExists()
            compose.onNodeWithContentDescription("클립 삭제").performScrollTo().performClick()
            compose.onNode(hasText("삭제") and hasAnyAncestor(isDialog())).performClick()
            compose.waitUntil(5000) {
                playback.state.value.deleting == null &&
                    compose.onAllNodesWithText("다시 듣기 0개").fetchSemanticsNodes().isNotEmpty()
            }
            val saved = runBlocking { requireNotNull(repository.detail("playback").first()).result() }
            assertEquals(1, saved.clips.size)
            assertEquals(initial.statistics, saved.statistics)
            assertEquals(saved.clips.single().clip.bytes, saved.totalClipBytes)
            assertTrue(saved.totalClipBytes < initial.totalClipBytes)
            val remainingSize = context.getString(R.string.clip_total_size, Formatter.formatFileSize(context, saved.totalClipBytes))
            compose.onNodeWithText(remainingSize).assertExists()
            compose.onNode(hasText("전체") and hasClickAction()).performScrollTo().performClick()
            compose.onNodeWithText("다시 듣기 1개").assertExists()
            compose.runOnIdle {
                playback.toggle(initial.clips.last())
                assertTrue(playback.state.value.failed)
            }
        } finally {
            playbackRef?.let { compose.runOnIdle { it.stop() } }
            scope.cancel()
            db.close()
            directory.listFiles()?.forEach { it.delete() }
            directory.delete()
        }
    }
}
