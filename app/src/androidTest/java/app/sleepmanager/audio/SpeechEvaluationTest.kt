package app.sleepmanager.audio

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.sleepmanager.domain.audio.PCM_FRAME_DURATION_MS
import app.sleepmanager.domain.audio.PCM_SAMPLE_RATE_HZ
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.detection.NoiseCandidateEvent
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier
import com.google.mediapipe.tasks.audio.core.RunningMode
import com.google.mediapipe.tasks.components.containers.AudioData
import com.google.mediapipe.tasks.core.BaseOptions
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.toList
import app.sleepmanager.domain.detection.FrameSpan
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SpeechEvaluationTest {
    @Test
    fun exportScores() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("speechEvaluation") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = requireNotNull(context.getExternalFilesDir("self10"))
        val files = directory.listFiles { file -> file.extension == "pcm" }.orEmpty().sortedBy { it.name }
        check(files.isNotEmpty())
        val calibration = requireNotNull(Calibration.from(-40.0, "evaluation"))
        val options = AudioClassifier.AudioClassifierOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("yamnet/yamnet.tflite").build())
            .setRunningMode(RunningMode.AUDIO_CLIPS)
            .setCategoryAllowlist(listOf("Snoring", "Speech"))
            .setScoreThreshold(0f)
            .build()
        AudioClassifier.createFromOptions(context, options).use { classifier ->
            File(directory, "speech.tsv").bufferedWriter().use { output ->
                output.appendLine("file\tframes\tstart\tend\tsnoring\tspeech\tsnoringMs\tspeechMs")
                for (file in files) {
                    val prefix = "${file.name}\t${file.length() / 3200}"
                    output.appendLine(prefix)
                    val speech = Peak()
                    val snoring = Peak()
                    val expected = mutableListOf<Triple<FrameSpan, Float, Float>>()
                    file.evaluationFrames().noiseCandidates(calibration).collect { event ->
                        when (event) {
                            is NoiseCandidateEvent.Window -> classify(classifier, event, speech, snoring)
                            is NoiseCandidateEvent.Completed -> {
                                check(speech.timeMs >= 0 && snoring.timeMs >= 0)
                                expected.add(Triple(event.span, snoring.score, speech.score))
                                output.appendLine(listOf(
                                    prefix, event.span.start, event.span.endExclusive,
                                    snoring.score, speech.score, snoring.timeMs, speech.timeMs,
                                ).joinToString("\t"))
                                speech.reset()
                                snoring.reset()
                            }
                            is NoiseCandidateEvent.Progress -> Unit
                        }
                    }
                    val actual = file.evaluationFrames().classifiedNoise(context, calibration).toList()
                        .map { Triple(it.span, it.snoringScore, it.speechScore) }
                    check(expected == actual) { "Production classification differed for ${file.name}" }
                    output.flush()
                }
            }
        }
    }

    private fun classify(
        classifier: AudioClassifier,
        window: NoiseCandidateEvent.Window,
        speech: Peak,
        snoring: Peak,
    ) {
        val format = AudioData.AudioDataFormat.builder().setSampleRate(PCM_SAMPLE_RATE_HZ.toFloat()).build()
        val audio = AudioData.create(format, window.samples.size)
        audio.load(normalizePcm(window.samples))
        for (result in classifier.classify(audio).classificationResults()) {
            val offset = result.timestampMs().orElse(-1L)
            check(offset >= 0)
            val time = window.audio.start * PCM_FRAME_DURATION_MS + offset
            if (time + YAMNET_WINDOW_MS <= window.newAudio.start * PCM_FRAME_DURATION_MS ||
                time >= window.newAudio.endExclusive * PCM_FRAME_DURATION_MS
            ) continue
            val categories = result.classifications().flatMap { it.categories() }
            speech.accept(categories.single { it.index() == 0 && it.categoryName() == "Speech" }.score(), time)
            snoring.accept(categories.single { it.index() == 38 && it.categoryName() == "Snoring" }.score(), time)
        }
    }

    private class Peak {
        var score = -1f
        var timeMs = -1L

        fun accept(value: Float, time: Long) {
            check(value in 0f..1f)
            if (value > score) {
                score = value
                timeMs = time
            }
        }

        fun reset() {
            score = -1f
            timeMs = -1L
        }
    }
}
