package app.yourdreamandroid.audio

import android.content.Context
import app.yourdreamandroid.domain.detection.AUDIO_SAMPLE_RATE_HZ
import app.yourdreamandroid.domain.detection.AudioClassifier
import app.yourdreamandroid.domain.detection.SnoringPrediction
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier as MediaPipeClassifier
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier.AudioClassifierOptions
import com.google.mediapipe.tasks.audio.core.RunningMode
import com.google.mediapipe.tasks.components.containers.AudioData
import com.google.mediapipe.tasks.core.BaseOptions

internal const val YAMNET_WINDOW_MS = 975L

internal fun normalizePcm(samples: ShortArray): FloatArray =
    FloatArray(samples.size) { samples[it] / 32768f }

internal class YamnetAudioClassifier(context: Context) : AudioClassifier {
    override val modelVersion = "yamnet/classification:1"

    private val classifier = MediaPipeClassifier.createFromOptions(
        context.applicationContext,
        AudioClassifierOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("yamnet/yamnet.tflite").build())
            .setRunningMode(RunningMode.AUDIO_CLIPS)
            .setCategoryAllowlist(listOf("Snoring"))
            .setScoreThreshold(0f)
            .build(),
    )

    override fun classify(samples: ShortArray): List<SnoringPrediction> {
        require(samples.isNotEmpty())
        val format = AudioData.AudioDataFormat.builder()
            .setSampleRate(AUDIO_SAMPLE_RATE_HZ.toFloat())
            .build()
        val audio = AudioData.create(format, samples.size)
        audio.load(normalizePcm(samples))
        // MediaPipe는 전체 클립을 975ms 모델 입력으로 분할한다.
        return classifier.classify(audio).classificationResults().map { result ->
            val category = result.classifications().flatMap { it.categories() }
                .single { it.categoryName() == "Snoring" && it.index() == 38 }
            check(category.score().isFinite() && category.score() in 0f..1f)
            val offsetMs = result.timestampMs().orElse(-1L)
            check(offsetMs >= 0)
            SnoringPrediction(offsetMs, YAMNET_WINDOW_MS, category.score())
        }
    }

    override fun close() = classifier.close()
}
