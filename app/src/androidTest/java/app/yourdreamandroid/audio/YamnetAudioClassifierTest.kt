package app.yourdreamandroid.audio

import android.Manifest
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.detection.FrameSpan
import app.yourdreamandroid.domain.detection.NoiseType
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class YamnetAudioClassifierTest {
    @Test
    fun candidateStreamRunsBundledModelAndKeepsUnclassifiedType() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val calibration = requireNotNull(Calibration.from(-36.0, "test:1"))
        val frames = List(30) {
            val samples = ShortArray(1600) { index -> if (index % 40 < 20) 4000 else -4000 }
            PcmFrame(samples, pcm16Dbfs(samples), "test:1")
        }
        val result = frames.asFlow().classifiedNoise(context, calibration).toList().single()
        assertEquals(FrameSpan(0, 30), result.span)
        assertEquals("yamnet/classification:1", result.modelVersion)
        assertNotNull(result.snoringScore)
        assertEquals(NoiseType.UNCLASSIFIED, result.type)
    }

    @Test
    fun bundledModelReturnsSnoringScoresForSilenceAndMicrophonePcm() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        val frames = withTimeout(10_000) { PcmCapture().frames().take(30).toList() }
        val pcm = ShortArray(48_000)
        frames.forEachIndexed { index, frame -> frame.samples.copyInto(pcm, index * 1600) }
        YamnetAudioClassifier(context).use { classifier ->
            for (input in listOf(ShortArray(3200), ShortArray(15_600), pcm)) {
                val predictions = classifier.classify(input)
                assertTrue(predictions.isNotEmpty())
                assertTrue(predictions.all { it.offsetMs >= 0 && it.score in 0f..1f })
                if (input.size == pcm.size) assertTrue(predictions.size > 1)
            }
        }
    }
}
