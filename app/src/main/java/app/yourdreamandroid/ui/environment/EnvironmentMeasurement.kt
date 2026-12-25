package app.yourdreamandroid.ui.environment

import app.yourdreamandroid.domain.audio.MIN_DBFS
import app.yourdreamandroid.domain.calibration.CalibrationFrame
import app.yourdreamandroid.domain.calibration.CalibrationProblem
import app.yourdreamandroid.domain.calibration.StageAnalysis
import app.yourdreamandroid.domain.calibration.analyzeStage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList

internal suspend fun <T> collectEnvironmentLevels(
    source: Flow<T>,
    frames: Int,
    onFrame: () -> Unit,
): List<T> = source.take(frames).onEach { onFrame() }.toList().also {
    check(it.size == frames)
}

internal fun measurementReading(
    samples: List<CalibrationFrame>,
    inputCheck: Boolean,
    stage: EnvironmentStage,
    priorRoute: String?,
): EnvironmentReading = when {
    samples.all { it.dbfs <= MIN_DBFS } -> EnvironmentReading.NoInput
    // 손뼉 반응에서 읽은 음량은 환경 측정 결과에 넣지 않는다.
    inputCheck -> EnvironmentReading.InputChecked(samples.maxOf { it.dbfs })
    else -> when (val analysis = analyzeStage(samples, stage == EnvironmentStage.Bedtime)) {
        is StageAnalysis.Invalid -> EnvironmentReading.Invalid(analysis)
        is StageAnalysis.Valid -> if (priorRoute != null && priorRoute != analysis.inputRoute) {
            EnvironmentReading.Invalid(StageAnalysis.Invalid(CalibrationProblem.InputChanged, analysis.summary))
        } else {
            EnvironmentReading.Measured(analysis)
        }
    }
}
