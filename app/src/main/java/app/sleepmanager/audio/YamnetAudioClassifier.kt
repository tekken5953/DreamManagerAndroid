package app.sleepmanager.audio

import android.content.Context
import app.sleepmanager.domain.audio.PCM_SAMPLE_RATE_HZ
import app.sleepmanager.domain.audio.PCM16_SCALE
import app.sleepmanager.domain.detection.AudioClassifier
import app.sleepmanager.domain.detection.AudioPrediction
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
private const val SPEECH_LABEL = "Speech"
private const val SPEECH_INDEX = 0

internal fun normalizePcm(samples: ShortArray): FloatArray =
    FloatArray(samples.size) { samples[it] / PCM16_SCALE.toFloat() }

internal class YamnetAudioClassifier(context: Context) : AudioClassifier {
    override val modelVersion = MODEL_VERSION

    private val classifier = MediaPipeClassifier.createFromOptions(
        context.applicationContext,
        AudioClassifierOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_ASSET_PATH).build())
            .setRunningMode(RunningMode.AUDIO_CLIPS)
            .setCategoryAllowlist(listOf(SNORING_LABEL, SPEECH_LABEL))
            .setScoreThreshold(0f)
            .build(),
    )

    override fun classify(samples: ShortArray): List<AudioPrediction> {
        require(samples.isNotEmpty())
        val format = AudioData.AudioDataFormat.builder()
            .setSampleRate(PCM_SAMPLE_RATE_HZ.toFloat())
            .build()
        val audio = AudioData.create(format, samples.size)
        audio.load(normalizePcm(samples))
        // MediaPipe는 전체 클립을 975ms 모델 입력으로 분할한다.
        return classifier.classify(audio).classificationResults().map { result ->
            val categories = result.classifications().flatMap { it.categories() }
            val category = categories.single { it.categoryName() == SNORING_LABEL && it.index() == SNORING_INDEX }
            val speech = categories.singleOrNull { it.categoryName() == SPEECH_LABEL && it.index() == SPEECH_INDEX }
                ?.score()?.takeIf { it in 0f..1f }
            check(category.score().isFinite() && category.score() in 0f..1f)
            val offsetMs = result.timestampMs().orElse(-1L)
            check(offsetMs >= 0)
            AudioPrediction(offsetMs, YAMNET_WINDOW_MS, category.score(), speech)
        }
    }

    override fun close() = classifier.close()
}
