package app.sleepmanager.audio

import android.Manifest
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresPermission
import app.sleepmanager.domain.audio.PCM_FRAMES_PER_SECOND
import app.sleepmanager.domain.audio.PCM_SAMPLE_RATE_HZ
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex

private const val INPUT_TIMEOUT_MS = 3_000L
private const val READ_RETRY_MS = 5L

internal data class PcmFrame(
    val samples: ShortArray, val dbfs: Double, val inputRoute: String?, val index: Long? = null,
    val mediaPlaying: Boolean = false,
)

internal class PcmCapture(private val sampleRateHz: Int = PCM_SAMPLE_RATE_HZ) {
    private val captureLock = Mutex()

    init {
        require(sampleRateHz > 0 && sampleRateHz % PCM_FRAMES_PER_SECOND == 0) {
            "표본율은 100ms 단위로 나눌 수 있어야 합니다."
        }
    }

    /** 수집 중에만 마이크를 사용한다. 전달한 샘플은 재사용하거나 별도 큐에 쌓지 않는다. */
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun frames(): Flow<PcmFrame> = flow {
        check(captureLock.tryLock()) { "이미 마이크 입력을 수집하고 있습니다." }
        try {
            val samplesPerFrame = sampleRateHz / PCM_FRAMES_PER_SECOND
            val recorder = openRecorder(samplesPerFrame)
            try {
                recorder.startRecording()
                check(recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    "마이크 입력을 시작하지 못했습니다."
                }
                var index = 0L
                while (true) {
                    val samples = ShortArray(samplesPerFrame)
                    readFrame(recorder, samples)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        check(recorder.activeRecordingConfiguration?.isClientSilenced != true) {
                            "다른 앱 또는 시스템에서 마이크 입력을 차단했습니다."
                        }
                    }
                    val route = recorder.routedDevice?.let { "${it.type}:${it.id}" }
                    emit(PcmFrame(samples, pcm16Dbfs(samples), route, index++))
                }
            } finally {
                try {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
                } finally {
                    // 녹음 중지에 실패해도 오디오 장치를 반환한다.
                    recorder.release()
                }
            }
        } finally {
            captureLock.unlock()
        }
    }.flowOn(Dispatchers.IO).buffer(Channel.RENDEZVOUS)

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private fun openRecorder(samplesPerFrame: Int): AudioRecord {
        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minimumBytes = AudioRecord.getMinBufferSize(sampleRateHz, channel, encoding)
        check(minimumBytes > 0) { "지원하지 않는 마이크 입력 설정입니다: $minimumBytes" }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRateHz,
            channel,
            encoding,
            maxOf(minimumBytes, samplesPerFrame * Short.SIZE_BYTES),
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            error("마이크 입력을 초기화하지 못했습니다.")
        }
        return recorder
    }

    private suspend fun readFrame(recorder: AudioRecord, samples: ShortArray) {
        var offset = 0
        val deadline = SystemClock.elapsedRealtime() + INPUT_TIMEOUT_MS
        while (offset < samples.size) {
            currentCoroutineContext().ensureActive()
            check(SystemClock.elapsedRealtime() < deadline) { "마이크 입력이 중단되었습니다." }
            // 부분 읽기는 이어 붙이고, 입력이 없으면 취소 가능한 대기를 한다.
            val count = recorder.read(samples, offset, samples.size - offset, AudioRecord.READ_NON_BLOCKING)
            check(count >= 0) { "마이크 입력을 읽지 못했습니다: $count" }
            if (count == 0) delay(READ_RETRY_MS) else offset += count
        }
    }
}
