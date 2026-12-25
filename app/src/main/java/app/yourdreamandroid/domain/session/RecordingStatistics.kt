package app.yourdreamandroid.domain.session

internal data class TimeSpan(val startMs: Long, val endMs: Long)

internal data class RecordingStatistics(
    val validMs: Long,
    val snoringCount: Int,
    val snoringMs: Long,
    val hourlyCount: Double?,
    val averageIntervalMs: Double?,
    val intervalCount: Int,
) {
    companion object {
        fun calculate(validMs: Long, snoring: List<TimeSpan>, gaps: List<TimeSpan>): RecordingStatistics {
            val spans = snoring.filter { it.endMs > it.startMs }.distinct().sortedBy { it.startMs }
            var duration = 0L
            var end = 0L
            for (span in spans) {
                duration += (span.endMs - maxOf(end, span.startMs)).coerceAtLeast(0)
                end = maxOf(end, span.endMs)
            }
            val intervals = spans.zipWithNext().mapNotNull { (previous, next) ->
                val interval = next.startMs - previous.startMs
                interval.takeIf {
                    it > 0 && gaps.none { gap -> gap.startMs < next.startMs && gap.endMs > previous.startMs }
                }
            }
            return RecordingStatistics(
                validMs = validMs,
                snoringCount = spans.size,
                snoringMs = duration,
                hourlyCount = if (validMs >= 3_600_000) spans.size * 3_600_000.0 / validMs else null,
                averageIntervalMs = if (validMs > 0 && intervals.isNotEmpty()) intervals.average() else null,
                intervalCount = if (validMs > 0) intervals.size else 0,
            )
        }
    }
}
