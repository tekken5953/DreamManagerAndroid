package app.yourdreamandroid.domain.calibration

internal data class CalibrationFrame(
    val dbfs: Double,
    val sampleCount: Int,
    val clippedSamples: Int,
    val inputRoute: String?,
)

internal data class LevelSummary(val medianDbfs: Double, val p90Dbfs: Double)

internal enum class CalibrationProblem {
    NoInput, Clipping, Unstable, ThresholdTooHigh, InputChanged, InputUnknown,
}

internal sealed interface StageAnalysis {
    data class Valid(val summary: LevelSummary, val inputRoute: String) : StageAnalysis
    data class Invalid(val problem: CalibrationProblem, val summary: LevelSummary? = null) : StageAnalysis
}

internal class SplReference private constructor(val referenceDbfs: Double, val referenceSplDb: Double) {
    fun estimate(dbfs: Double): Double? = dbfs.takeIf { it > -120.0 && it < 0.0 }
        ?.let { referenceSplDb + (it - referenceDbfs) }

    companion object {
        fun from(referenceDbfs: Double, referenceSplDb: Double): SplReference? =
            if (referenceDbfs > -120.0 && referenceDbfs < 0.0 && referenceSplDb in 0.0..140.0) {
                SplReference(referenceDbfs, referenceSplDb)
            } else {
                null
            }
    }
}

internal class Calibration private constructor(
    val p90Dbfs: Double,
    val inputRoute: String,
    val splReference: SplReference?,
) {
    val entryDbfs = p90Dbfs + 6
    val exitDbfs = entryDbfs - 3

    companion object {
        fun from(p90Dbfs: Double, inputRoute: String, splReference: SplReference? = null): Calibration? =
            if (p90Dbfs >= -120.0 && p90Dbfs < -6.0 && inputRoute.isNotBlank()) {
                Calibration(p90Dbfs, inputRoute, splReference)
            } else {
                null
            }
    }
}

internal fun analyzeStage(frames: List<CalibrationFrame>, finalStage: Boolean): StageAnalysis {
    val sorted = frames.map { it.dbfs }.sorted()
    if (sorted.isEmpty() || sorted.all { it <= -120.0 }) {
        return StageAnalysis.Invalid(CalibrationProblem.NoInput)
    }
    val summary = LevelSummary(percentile(sorted, 0.5), percentile(sorted, 0.9))
    val routes = frames.mapNotNull { it.inputRoute }.distinct()
    val problem = when {
        routes.size > 1 -> CalibrationProblem.InputChanged
        routes.isEmpty() -> CalibrationProblem.InputUnknown
        // 초기 검증값: 포화 샘플이 1% 이상이거나 P90과 P10의 차가 12 dB를 넘으면 다시 측정한다.
        frames.sumOf { it.clippedSamples } >= frames.sumOf { it.sampleCount } * 0.01 -> CalibrationProblem.Clipping
        finalStage && Calibration.from(summary.p90Dbfs, routes.single()) == null -> CalibrationProblem.ThresholdTooHigh
        summary.p90Dbfs - percentile(sorted, 0.1) > 12.0 -> CalibrationProblem.Unstable
        else -> null
    }
    return if (problem == null) StageAnalysis.Valid(summary, routes.single())
    else StageAnalysis.Invalid(problem, summary)
}

private fun percentile(sorted: List<Double>, fraction: Double): Double {
    // 인접한 두 표본 사이를 선형 보간한다.
    val position = (sorted.lastIndex) * fraction
    val left = position.toInt()
    val right = minOf(left + 1, sorted.lastIndex)
    return sorted[left] + (sorted[right] - sorted[left]) * (position - left)
}
