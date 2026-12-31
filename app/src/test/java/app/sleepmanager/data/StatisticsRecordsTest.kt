package app.sleepmanager.data

import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.TimeSpan
import org.junit.Assert.*
import org.junit.Test

class StatisticsRecordsTest {
    @Test fun convertsLegacyMetadataAndKeepsSessionsWithoutEvents() {
        val legacy = RecordingSession("old", "p", 1000, validMs = 3_600_000,
            p90Dbfs = -40.0, inputRoute = "mic", status = RecordingStatus.COMPLETED)
        val event = RecordingEvent("old", 100, 500, NoiseType.SUSPECTED_SLEEP_TALKING.name,
            -20.0, null, null)
        val records = listOf(
            StatisticsRecord(legacy, listOf(event, event.copy(type = "UNKNOWN")), listOf(RecordingGap("old", 600, 800))),
            StatisticsRecord(legacy.copy(id = "empty", status = RecordingStatus.ERROR), emptyList(), emptyList()),
        ).toStatisticsRecords()
        assertEquals(2, records.sessions.size)
        assertTrue(records.sessions.first().completed)
        assertNull(records.sessions.first().speechAnalysisEnabled)
        assertEquals(listOf(TimeSpan(600, 800)), records.sessions.first().gaps)
        assertFalse(records.sessions.last().completed)
        assertEquals(1, records.events.size)
        assertEquals(NoiseType.SUSPECTED_SLEEP_TALKING, records.events.single().type)
    }
}
