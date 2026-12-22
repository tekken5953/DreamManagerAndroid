package app.yourdreamandroid.audio

import android.Manifest
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PcmCaptureTest {
    @Test
    fun readsCompleteFramesAndReopensAfterCollectionEnds() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.RECORD_AUDIO,
        )
        val capture = PcmCapture()

        // 첫 수집이 끝난 뒤 같은 객체로 마이크를 다시 열 수 있는지 확인한다.
        repeat(2) {
            val frames = withTimeout(5_000) { capture.frames().take(2).toList() }
            assertEquals(2, frames.size)
            assertTrue(frames.all { it.samples.size == 1_600 && it.dbfs in -120.0..0.0 })
        }
    }
}
