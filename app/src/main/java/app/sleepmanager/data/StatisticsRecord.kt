package app.sleepmanager.data

import androidx.room.Embedded
import androidx.room.Relation
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.StatisticsEvent
import app.sleepmanager.domain.session.StatisticsSession
import app.sleepmanager.domain.session.TimeSpan

internal data class StatisticsRecord(
    @Embedded val session: RecordingSession,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val events: List<RecordingEvent>,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val gaps: List<RecordingGap>,
)

internal data class StatisticsRecords(
    val sessions: List<StatisticsSession>,
    val events: List<StatisticsEvent>,
)

internal fun List<StatisticsRecord>.toStatisticsRecords() = StatisticsRecords(
    sessions = map { record ->
        val session = record.session
        StatisticsSession(
            id = session.id,
            startedAtMs = session.startedAtMs,
            validMs = session.validMs,
            completed = session.status == RecordingStatus.COMPLETED,
            speechAnalysisEnabled = session.speechAnalysisEnabled,
            elapsedMs = session.elapsedMs,
            gaps = record.gaps.map { TimeSpan(it.startMs, it.endMs) },
        )
    },
    events = flatMap { record ->
        record.events.mapNotNull { event ->
            NoiseType.entries.find { it.name == event.type }?.let { type ->
                StatisticsEvent(event.sessionId, type, TimeSpan(event.startMs, event.endMs))
            }
        }
    },
)
