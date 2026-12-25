package app.yourdreamandroid.audio

import android.content.Context
import app.yourdreamandroid.domain.audio.PCM_SAMPLE_RATE_HZ
import app.yourdreamandroid.domain.audio.PCM16_SCALE
import app.yourdreamandroid.domain.detection.AudioClassifier
import app.yourdreamandroid.domain.detection.SnoringPrediction
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier as MediaPipeClassifier
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier.AudioClassifierOptions
import com.google.mediapipe.tasks.audio.core.RunningMode
import com.google.mediapipe.tasks.components.containers.AudioData
import com.google.mediapipe.tasks.core.BaseOptions

internal const val YAMNET_WINDOW_MS = 975L
private const val MODEL_ASSET_PATH = "yamnet/yamnet.tflite"
private const val MODEL_VERSION = "yamnet/classification:1"
private const val SNORING_LABEL = "Snoring"
private const val SNORING_INDEX = 38

internal fun normalizePcm(samples: ShortArray): FloatArray =
    FloatArray(samples.size) { samples[it] / PCM16_SCALE.toFloat() }

internal class YamnetAudioClassifier(context: Context) : AudioClassifier {
    override val modelVersion = MODEL_VERSION

    private val classifier = MediaPipeClassifier.createFromOptions(
        context.applicationContext,
        AudioClassifierOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_ASSET_PATH).build())
            .setRunningMode(RunningMode.AUDIO_CLIPS)
            .setCategoryAllowlist(listOf(SNORING_LABEL))
            .setScoreThreshold(0f)
            .build(),
    )

    override fun classify(samples: ShortArray): List<SnoringPrediction> {
        require(samples.isNotEmpty())
        val format = AudioData.AudioDataFormat.builder()
            .setSampleRate(PCM_SAMPLE_RATE_HZ.toFloat())
            .build()
        val audio = AudioData.create(format, samples.size)
        audio.load(normalizePcm(samples))
        // MediaPipe는 전체 클립을 975ms 모델 입력으로 분할한다.
        return classifier.classify(audio).classificationResults().map { result ->
            val category = result.classifications().flatMap { it.categories() }
                .single { it.categoryName() == SNORING_LABEL && it.index() == SNORING_INDEX }
            check(category.score().isFinite() && category.score() in 0f..1f)
            val offsetMs = result.timestampMs().orElse(-1L)
            check(offsetMs >= 0)
            SnoringPrediction(offsetMs, YAMNET_WINDOW_MS, category.score())
        }
    }

    override fun close() = classifier.close()
}
