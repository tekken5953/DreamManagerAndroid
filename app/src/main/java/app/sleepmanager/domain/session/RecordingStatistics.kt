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

internal data class EventStatistics(
    val count: Int,
    val durationMs: Long,
    val hourlyCount: Double?,
    val durationPercent: Double?,
    val averageDurationMs: Double?,
    val longestDurationMs: Long?,
    val averageIntervalMs: Double?,
    val intervalCount: Int,
)

internal data class RecordingStatistics(
    val validMs: Long,
    val snoring: EventStatistics,
    val sleepTalking: EventStatistics? = null,
    val firstSnoringOffsetMs: Long? = null,
    val firstSpeechOffsetMs: Long? = null,
    val snoringByHour: List<SnoringHour> = emptyList(),
    val gapMs: Long = 0,
) {
    val snoringCount: Int get() = snoring.count
    val snoringMs: Long get() = snoring.durationMs
    val hourlyCount: Double? get() = snoring.hourlyCount
    val averageIntervalMs: Double? get() = snoring.averageIntervalMs
    val intervalCount: Int get() = snoring.intervalCount

    companion object {
        fun calculate(
            validMs: Long,
            snoring: List<TimeSpan>,
            gaps: List<TimeSpan>,
            sleepTalking: List<TimeSpan>? = null,
            window: RecordingWindow? = null,
        ): RecordingStatistics {
            val sortedGaps = validSpans(gaps)
            val elapsed = elapsedTime(validMs, window?.elapsedMs, sortedGaps)
            val limit = elapsed.takeIf { window != null && it > 0 } ?: Long.MAX_VALUE
            val spans = eventsInSession(snoring, limit)
            val speechSpans = sleepTalking?.let { eventsInSession(it, limit) }
            return RecordingStatistics(
                validMs = validMs,
                snoring = summarize(validMs, spans, sortedGaps),
                sleepTalking = speechSpans?.let { summarize(validMs, it, sortedGaps) },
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

        private fun elapsedTime(validMs: Long, elapsedMs: Long?, sortedGaps: List<TimeSpan>) =
            elapsedMs?.takeIf { it > 0 } ?: (validMs + unionDuration(sortedGaps))

        fun eventLimit(session: StatisticsSession) =
            elapsedTime(session.validMs, session.elapsedMs, validSpans(session.gaps))

        fun eventsInSession(events: List<TimeSpan>, limit: Long) =
            validSpans(events.filter { it.startMs in 0 until limit })

        private fun validSpans(events: List<TimeSpan>) =
            events.filter { it.endMs > it.startMs }.distinct().sortedBy { it.startMs }

        private fun summarize(validMs: Long, spans: List<TimeSpan>, gaps: List<TimeSpan>): EventStatistics {
            val hourMs = TimeUnit.HOURS.toMillis(1)
            val hourly = if (validMs >= hourMs) spans.size * hourMs.toDouble() / validMs else null
            val duration = unionDuration(spans)
            val durations = spans.map { it.endMs - it.startMs }
            val intervals = if (validMs > 0) validIntervals(spans, gaps) else emptyList()
            return EventStatistics(
                count = spans.size,
                durationMs = duration,
                hourlyCount = hourly,
                durationPercent = if (validMs > 0) duration * 100.0 / validMs else null,
                averageDurationMs = durations.takeIf { it.isNotEmpty() }?.average(),
                longestDurationMs = durations.maxOrNull(),
                averageIntervalMs = intervals.takeIf { it.isNotEmpty() }?.average(),
                intervalCount = intervals.size,
            )
        }

        // 시작 시각순으로 정렬된 유효 구간을 받는다.
        fun unionDuration(spans: List<TimeSpan>, fromMs: Long = 0, untilMs: Long = Long.MAX_VALUE): Long {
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
