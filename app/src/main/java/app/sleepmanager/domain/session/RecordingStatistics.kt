package app.sleepmanager.domain.session

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

internal data class TimeSpan(val startMs: Long, val endMs: Long)

internal data class RecordingWindow(
    val startedAtMs: Long,
    val elapsedMs: Long,
    val zone: ZoneId = ZoneId.systemDefault(),
)

internal data class SnoringHour(
    val start: ZonedDateTime,
    val endExclusive: ZonedDateTime,
    val count: Int,
    val missingMs: Long,
) {
    val fullyMissing: Boolean
        get() = missingMs == ChronoUnit.MILLIS.between(start, endExclusive)
}

internal data class EventStatistics(val count: Int, val durationMs: Long, val hourlyCount: Double?)

internal data class RecordingStatistics(
    val validMs: Long,
    val snoringCount: Int,
    val snoringMs: Long,
    val hourlyCount: Double?,
    val averageIntervalMs: Double?,
    val intervalCount: Int,
    val sleepTalking: EventStatistics? = null,
    val firstSnoringOffsetMs: Long? = null,
    val firstSpeechOffsetMs: Long? = null,
    val snoringByHour: List<SnoringHour> = emptyList(),
    val gapMs: Long = 0,
) {
    companion object {
        fun calculate(
            validMs: Long,
            snoring: List<TimeSpan>,
            gaps: List<TimeSpan>,
            sleepTalking: List<TimeSpan>? = null,
            window: RecordingWindow? = null,
        ): RecordingStatistics {
            val sortedGaps = validSpans(gaps)
            val elapsed = window?.elapsedMs?.takeIf { it > 0 } ?: (validMs + unionDuration(sortedGaps))
            val limit = elapsed.takeIf { window != null && it > 0 } ?: Long.MAX_VALUE
            fun eventsInSession(events: List<TimeSpan>) =
                validSpans(events.filter { it.startMs in 0 until limit })
            val spans = eventsInSession(snoring)
            val summary = summarize(validMs, spans)
            val intervals = validIntervals(spans, sortedGaps)
            val speechSpans = sleepTalking?.let(::eventsInSession)
            return RecordingStatistics(
                validMs = validMs,
                snoringCount = summary.count,
                snoringMs = summary.durationMs,
                hourlyCount = summary.hourlyCount,
                averageIntervalMs = if (validMs > 0 && intervals.isNotEmpty()) intervals.average() else null,
                intervalCount = if (validMs > 0) intervals.size else 0,
                sleepTalking = speechSpans?.let { summarize(validMs, it) },
                firstSnoringOffsetMs = spans.firstOrNull()?.startMs,
                firstSpeechOffsetMs = speechSpans?.firstOrNull()?.startMs,
                gapMs = unionDuration(sortedGaps, untilMs = limit),
                snoringByHour = if (window != null && validMs > 0) {
                    groupByHour(window, elapsed, spans, sortedGaps)
                } else emptyList(),
            )
        }

        private fun groupByHour(
            window: RecordingWindow,
            elapsedMs: Long,
            spans: List<TimeSpan>,
            gaps: List<TimeSpan>,
        ): List<SnoringHour> = buildList {
            val origin = Instant.ofEpochMilli(window.startedAtMs)
            val finish = origin.plusMillis(elapsedMs)
            var start = origin.atZone(window.zone)
            var eventIndex = 0
            var gapIndex = 0
            while (start.toInstant() < finish) {
                // 현지 정각과 표준시 전환 중 먼저 오는 경계에서 구간을 나눈다.
                val nextHour = start.toOffsetDateTime().truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()
                val transition = window.zone.rules.nextTransition(start.toInstant())
                val end = minOf(nextHour, transition?.instant ?: finish, finish)
                val fromMs = origin.until(start.toInstant(), ChronoUnit.MILLIS)
                val toMs = origin.until(end, ChronoUnit.MILLIS)
                val firstIndex = eventIndex
                while (eventIndex < spans.size && spans[eventIndex].startMs < toMs) eventIndex++
                while (gapIndex < gaps.size && gaps[gapIndex].endMs <= fromMs) gapIndex++
                val missing = unionDuration(gaps.subList(gapIndex, gaps.size), fromMs, toMs)
                val endLocal = end.atZone(window.zone)
                add(SnoringHour(start, endLocal, eventIndex - firstIndex, missing))
                start = endLocal
            }
        }

        private fun validSpans(events: List<TimeSpan>) =
            events.filter { it.endMs > it.startMs }.distinct().sortedBy { it.startMs }

        private fun summarize(validMs: Long, spans: List<TimeSpan>): EventStatistics {
            val hourMs = TimeUnit.HOURS.toMillis(1)
            val hourly = if (validMs >= hourMs) spans.size * hourMs.toDouble() / validMs else null
            return EventStatistics(spans.size, unionDuration(spans), hourly)
        }

        private fun unionDuration(spans: List<TimeSpan>, fromMs: Long = 0, untilMs: Long = Long.MAX_VALUE): Long {
            // 이미 계산한 구간과 겹치는 시간을 제외해 누적 지속 시간의 중복 합산을 방지한다.
            var duration = 0L
            var end = fromMs
            for (span in spans) {
                if (span.startMs >= untilMs || end >= untilMs) break
                duration += (minOf(span.endMs, untilMs) - maxOf(end, span.startMs)).coerceAtLeast(0)
                end = maxOf(end, span.endMs)
            }
            return duration
        }

        private fun validIntervals(spans: List<TimeSpan>, gaps: List<TimeSpan>): List<Long> {
            var gapIndex = 0
            return spans.zipWithNext().mapNotNull { (previous, next) ->
                val interval = next.startMs - previous.startMs
                // 녹음 누락 구간을 가로지르는 이벤트 간격은 통계에서 제외한다.
                while (gapIndex < gaps.size && gaps[gapIndex].endMs <= previous.startMs) gapIndex++
                interval.takeIf { it > 0 && (gapIndex == gaps.size || gaps[gapIndex].startMs >= next.startMs) }
            }
        }
    }
}
