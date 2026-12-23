package app.yourdreamandroid.audio

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.yourdreamandroid.domain.calibration.Calibration
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Optional offline evaluation of externally supplied, licensed 16 kHz mono PCM16 files. */
@RunWith(AndroidJUnit4::class)
class SnoringEvaluationTest {
    @Test
    fun exportCandidateScores() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("yd11Evaluation") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = requireNotNull(context.getExternalFilesDir("yd11"))
        val inputs = directory.listFiles { file -> file.extension == "pcm" }.orEmpty().sortedBy { it.name }
        assertTrue("No evaluation audio supplied", inputs.isNotEmpty())
        val reference = requireNotNull(Calibration.from(-40.0, "evaluation"))

        File(directory, "scores.tsv").bufferedWriter().use { output ->
            output.appendLine("file\tframes\tstart\tend\tpeakDbfs\tscore\ttype")
            YamnetAudioClassifier(context).use { classifier ->
                for (input in inputs) {
                    val frames = input.length() / 3200L
                    val scores = flow {
                        input.inputStream().buffered().use { stream ->
                            val bytes = ByteArray(3200)
                            repeat(frames.toInt()) {
                                check(stream.readNBytes(bytes, 0, bytes.size) == bytes.size)
                                val samples = ShortArray(1600)
                                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
                                emit(PcmFrame(samples, pcm16Dbfs(samples), "evaluation"))
                            }
                        }
                    }.noiseCandidates(reference).classifyNoise(classifier).toList()
                    output.appendLine("${input.name}\t$frames\t\t\t\t\t")
                    for (candidate in scores) {
                        checkNotNull(candidate.snoringScore) { "Inference failed for ${input.name}" }
                        output.appendLine(listOf(
                            input.name, frames, candidate.span.start, candidate.span.endExclusive,
                            candidate.peakDbfs, candidate.snoringScore, candidate.type,
                        ).joinToString("\t"))
                    }
                    output.flush()
                }
            }
        }
    }
}
