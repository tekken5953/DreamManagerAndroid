package app.sleepmanager.audio

import android.Manifest
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.sleepmanager.MainActivity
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

        // 앱이 전경에 있는 실제 환경 측정 경로와 같은 조건에서 재수집을 검증한다.
        ActivityScenario.launch(MainActivity::class.java).use {
            repeat(2) {
                val frames = withTimeout(5_000) { capture.frames().take(2).toList() }
                assertEquals(2, frames.size)
                assertTrue(frames.all { it.samples.size == 1_600 && it.dbfs in -120.0..0.0 })
            }
        }
    }
}
