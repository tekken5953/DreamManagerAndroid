package app.yourdreamandroid.domain.calibration

import app.yourdreamandroid.domain.audio.MAX_DBFS
import app.yourdreamandroid.domain.audio.MIN_DBFS

private const val ENTRY_MARGIN_DB = 6.0
private const val EXIT_MARGIN_DB = 3.0
private const val CLIPPING_RATIO = 0.01
private const val MAX_LEVEL_SPREAD_DB = 12.0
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
    // 외부 소음계 기준과 측정 당시 dBFS의 차이를 적용해 음압을 추정한다.
    fun estimate(dbfs: Double): Double? = dbfs.takeIf { it > MIN_DBFS && it < MAX_DBFS }
        ?.let { referenceSplDb + (it - referenceDbfs) }

    companion object {
        fun from(referenceDbfs: Double, referenceSplDb: Double): SplReference? =
            if (referenceDbfs > MIN_DBFS && referenceDbfs < MAX_DBFS && referenceSplDb in 0.0..140.0) {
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
    // 진입과 이탈 기준에 차이를 두어 경계 음량에서 후보가 반복 생성되는 것을 방지한다.
    val entryDbfs = p90Dbfs + ENTRY_MARGIN_DB
    val exitDbfs = entryDbfs - EXIT_MARGIN_DB

    companion object {
        fun from(p90Dbfs: Double, inputRoute: String, splReference: SplReference? = null): Calibration? =
            if (p90Dbfs >= MIN_DBFS && p90Dbfs < MAX_DBFS - ENTRY_MARGIN_DB && inputRoute.isNotBlank()) {
                Calibration(p90Dbfs, inputRoute, splReference)
            } else {
                null
            }
    }
}

internal fun analyzeStage(frames: List<CalibrationFrame>, finalStage: Boolean): StageAnalysis {
    val sorted = frames.map { it.dbfs }.sorted()
    if (sorted.isEmpty() || sorted.all { it <= MIN_DBFS }) {
        return StageAnalysis.Invalid(CalibrationProblem.NoInput)
    }
    val summary = LevelSummary(percentile(sorted, 0.5), percentile(sorted, 0.9))
    val routes = frames.mapNotNull { it.inputRoute?.takeIf(String::isNotBlank) }.distinct()
    val problem = when {
        routes.size > 1 -> CalibrationProblem.InputChanged
        frames.any { it.inputRoute.isNullOrBlank() } -> CalibrationProblem.InputUnknown
        // 초기 검증값: 포화 샘플이 1% 이상이거나 P90과 P10의 차가 12 dB를 넘으면 다시 측정한다.
        frames.sumOf { it.clippedSamples } >= frames.sumOf { it.sampleCount } * CLIPPING_RATIO -> CalibrationProblem.Clipping
        finalStage && Calibration.from(summary.p90Dbfs, routes.single()) == null -> CalibrationProblem.ThresholdTooHigh
        summary.p90Dbfs - percentile(sorted, 0.1) > MAX_LEVEL_SPREAD_DB -> CalibrationProblem.Unstable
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
