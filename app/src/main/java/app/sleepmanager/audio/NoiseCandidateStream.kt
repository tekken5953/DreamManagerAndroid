package app.sleepmanager.audio

import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.audio.PCM_FRAMES_PER_SECOND
import app.sleepmanager.domain.detection.CandidateSettings
import app.sleepmanager.domain.detection.NoiseCandidateEvent
import app.sleepmanager.domain.detection.NoiseCandidateExtractor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

internal fun Flow<PcmFrame>.noiseCandidates(
    calibration: Calibration,
    settings: CandidateSettings = CandidateSettings(),
    clips: ClipCapture? = null,
    trackSpeechGroups: Boolean = false,
): Flow<NoiseCandidateEvent> = flow {
    val extractor = NoiseCandidateExtractor(calibration.entryDbfs, calibration.exitDbfs, settings)
    var index = 0L
    collect { frame ->
        // 저장한 기준은 같은 입력 장치에만 적용한다.
        val current = frame.index ?: index
        if (frame.inputRoute != calibration.inputRoute || current > index) {
            extractor.finish().forEach { emit(it) }
            clips?.finishSegment()
            if (trackSpeechGroups) emit(NoiseCandidateEvent.Progress(current,
                missingFrames = (current - index).coerceAtLeast(0), routeChanged = frame.inputRoute != calibration.inputRoute))
        }
        if (frame.inputRoute == calibration.inputRoute) {
            clips?.frame(current, frame.samples)
            extractor.accept(current, frame.dbfs, frame.samples, frame.mediaPlaying).forEach { emit(it) }
            if (trackSpeechGroups && extractor.isIdle && (current + 1) % PCM_FRAMES_PER_SECOND == 0L) {
                emit(NoiseCandidateEvent.Progress(current + 1))
            }
        }
        index = current + 1
    }
    extractor.finish().forEach { emit(it) }
    clips?.finishSegment()
}
