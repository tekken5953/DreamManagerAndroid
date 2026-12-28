package app.sleepmanager.ui.session

import app.sleepmanager.R
import app.sleepmanager.data.RecordingDetail
import app.sleepmanager.data.RecordingClip
import app.sleepmanager.data.RecordingEvent
import app.sleepmanager.data.RecordingSession
import app.sleepmanager.data.RecordingStatus
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.domain.session.EventStatistics
import app.sleepmanager.domain.session.PlaybackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionResultTest {
    @Test fun clipsJoinEventsAndFilterInTimeOrder() {
        val events = listOf(event(100, 700, NoiseType.SUSPECTED_SNORING),
            event(900, 1500, NoiseType.SUSPECTED_SLEEP_TALKING))
        val clips = listOf(RecordingClip("id", 900, 1500, 800, 1700, "b.m4a", 100, 0, number = 2),
            RecordingClip("id", 100, 700, 0, 800, "a.m4a", 100, 0, number = 1),
            RecordingClip("id", 10, 20, 0, 100, "missing.m4a", 100, 0))
        val result = RecordingDetail(legacy, events, emptyList(), clips).result()
        assertEquals(200L, result.totalClipBytes)
        assertEquals(listOf("a.m4a", "b.m4a"), result.clips.map { it.clip.fileName })
        assertEquals(listOf("b.m4a"), result.clips.filtered(NoiseType.SUSPECTED_SLEEP_TALKING).map { it.clip.fileName })
        assertEquals(2, result.clips.filtered(NoiseType.SUSPECTED_SLEEP_TALKING).single().clip.number)
        val afterDeletion = RecordingDetail(legacy, events, emptyList(), listOf(clips.first())).result()
        assertEquals(2, afterDeletion.clips.single().clip.number)
        assertEquals(100L, afterDeletion.totalClipBytes)
        assertEquals(0L, afterDeletion.copy(clips = emptyList()).totalClipBytes)
        assertEquals(emptyList<ClipItem>(), result.clips.filtered(NoiseType.UNCLASSIFIED))
        assertEquals(1, result.statistics.snoringCount)
        assertEquals(1, result.statistics.sleepTalking?.count)
    }
    private val legacy = RecordingSession("id", "process", 0, validMs = 7_200_000,
        p90Dbfs = -40.0, inputRoute = "mic", status = RecordingStatus.COMPLETED)

    private fun event(start: Long, end: Long, type: NoiseType) =
        RecordingEvent("id", start, end, type.name, -20.0, "yamnet", 0.8f)

    @Test fun warnsOnlyForConfirmedPlaybackAndAvailableAnalysis() {
        for (playback in PlaybackStatus.entries + null) {
            val session = legacy.copy(playbackAtStart = playback, speechAnalysisEnabled = true)
            val detail = RecordingDetail(session, emptyList(), emptyList())
            assertEquals(playback == PlaybackStatus.ACTIVE, detail.result().showPlaybackWarning)
            val old = detail.copy(session = session.copy(speechAnalysisEnabled = null))
            assertEquals(false, old.result().showPlaybackWarning)
        }
    }

    @Test fun hourlyNoticeMatchesValidTimeAndLegacyDisplay() {
        fun resultAt(ms: Long, enabled: Boolean? = true): SessionResult {
            val session = legacy.copy(validMs = ms, speechAnalysisEnabled = enabled)
            return RecordingDetail(session, emptyList(), emptyList()).result()
        }
        assertEquals(R.string.statistics_hourly_insufficient, resultAt(0, null).hourlyNotice)
        assertEquals(R.string.statistics_unavailable, resultAt(0).hourlyNotice)
        assertEquals(R.string.statistics_hourly_insufficient, resultAt(3_599_999).hourlyNotice)
        assertNull(resultAt(3_600_000).hourlyNotice)
    }

    @Test fun distinguishesMissingAnalysisFromZeroAndPreservesLegacySpeech() {
        val old = RecordingDetail(legacy, emptyList(), emptyList())
        assertNull(old.result().statistics.sleepTalking)
        val enabled = legacy.copy(speechAnalysisEnabled = true)
        assertEquals(EventStatistics(0, 0, 0.0), old.copy(session = enabled).result().statistics.sleepTalking)
        val speech = event(100, 700, NoiseType.SUSPECTED_SLEEP_TALKING)
        assertEquals(EventStatistics(1, 600, 0.5), old.copy(events = listOf(speech)).result().statistics.sleepTalking)
    }

    @Test fun interruptedSessionSeparatesOverlappingEventsByType() {
        val session = legacy.copy(status = RecordingStatus.INTERRUPTED, playbackAtStart = PlaybackStatus.ACTIVE,
            speechAnalysisEnabled = true)
        val speech = event(500, 2000, NoiseType.SUSPECTED_SLEEP_TALKING)
        val detail = RecordingDetail(session, listOf(
            speech, speech, event(1000, 2500, NoiseType.SUSPECTED_SLEEP_TALKING),
            event(0, 400, NoiseType.SUSPECTED_SNORING), event(3000, 3100, NoiseType.UNCLASSIFIED),
        ), emptyList())
        val result = detail.result()
        assertEquals(PlaybackStatus.ACTIVE, result.session.playbackAtStart)
        assertEquals(EventStatistics(2, 2000, 1.0), result.statistics.sleepTalking)
        assertEquals(1, result.statistics.snoringCount)
        assertEquals(400L, result.statistics.snoringMs)
        assertEquals(1, result.unclassifiedCount)
        val short = detail.copy(session = session.copy(validMs = 3_599_999))
        assertNull(requireNotNull(short.result().statistics.sleepTalking).hourlyCount)
    }
}
