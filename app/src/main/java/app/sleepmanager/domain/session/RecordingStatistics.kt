package app.sleepmanager.domain.session

import java.util.concurrent.TimeUnit

internal data class TimeSpan(val startMs: Long, val endMs: Long)

internal data class EventStatistics(val count: Int, val durationMs: Long, val hourlyCount: Double?)

internal data class RecordingStatistics(
    val validMs: Long,
    val snoringCount: Int,
    val snoringMs: Long,
    val hourlyCount: Double?,
    val averageIntervalMs: Double?,
    val intervalCount: Int,
    val sleepTalking: EventStatistics? = null,
) {
    companion object {
        fun calculate(
            validMs: Long,
            snoring: List<TimeSpan>,
            gaps: List<TimeSpan>,
            sleepTalking: List<TimeSpan>? = null,
        ): RecordingStatistics {
            val spans = validSpans(snoring)
            val summary = summarize(validMs, spans)
            val intervals = validIntervals(spans, gaps)
            return RecordingStatistics(
                validMs = validMs,
                snoringCount = summary.count,
                snoringMs = summary.durationMs,
                hourlyCount = summary.hourlyCount,
                averageIntervalMs = if (validMs > 0 && intervals.isNotEmpty()) intervals.average() else null,
                intervalCount = if (validMs > 0) intervals.size else 0,
                sleepTalking = sleepTalking?.let { summarize(validMs, validSpans(it)) },
            )
        }

        private fun validSpans(events: List<TimeSpan>) =
            events.filter { it.endMs > it.startMs }.distinct().sortedBy { it.startMs }

        private fun summarize(validMs: Long, spans: List<TimeSpan>): EventStatistics {
            val hourMs = TimeUnit.HOURS.toMillis(1)
            val hourly = if (validMs >= hourMs) spans.size * hourMs.toDouble() / validMs else null
            return EventStatistics(spans.size, unionDuration(spans), hourly)
        }

        private fun unionDuration(spans: List<TimeSpan>): Long {
            // 이미 계산한 구간과 겹치는 시간을 제외해 누적 지속 시간의 중복 합산을 방지한다.
            var duration = 0L
            var end = 0L
            for (span in spans) {
                duration += (span.endMs - maxOf(end, span.startMs)).coerceAtLeast(0)
                end = maxOf(end, span.endMs)
            }
            return duration
        }

        private fun validIntervals(spans: List<TimeSpan>, gaps: List<TimeSpan>): List<Long> =
            spans.zipWithNext().mapNotNull { (previous, next) ->
                val interval = next.startMs - previous.startMs
                // 녹음 누락 구간을 가로지르는 이벤트 간격은 통계에서 제외한다.
                interval.takeIf {
                    it > 0 && gaps.none { gap -> gap.startMs < next.startMs && gap.endMs > previous.startMs }
                }
            }
    }
}
