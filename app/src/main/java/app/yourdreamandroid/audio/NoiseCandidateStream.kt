package app.yourdreamandroid.audio

import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.detection.CandidateSettings
import app.yourdreamandroid.domain.detection.NoiseCandidateEvent
import app.yourdreamandroid.domain.detection.NoiseCandidateExtractor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

internal fun Flow<PcmFrame>.noiseCandidates(
    calibration: Calibration,
    settings: CandidateSettings = CandidateSettings(),
): Flow<NoiseCandidateEvent> = flow {
    val extractor = NoiseCandidateExtractor(calibration.entryDbfs, calibration.exitDbfs, settings)
    var index = 0L
    collect { frame ->
        // 저장한 기준은 같은 입력 장치에만 적용한다.
        val events = if (frame.inputRoute == calibration.inputRoute) {
            extractor.accept(frame.index ?: index, frame.dbfs, frame.samples)
        } else {
            extractor.finish()
        }
        events.forEach { emit(it) }
        index++
    }
    extractor.finish().forEach { emit(it) }
}
