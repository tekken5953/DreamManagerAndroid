package app.sleepmanager.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import app.sleepmanager.domain.audio.PCM_SAMPLE_RATE_HZ
import java.io.File
import java.nio.ByteOrder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

internal suspend fun encodeClip(samples: ShortArray, file: File) = withTimeout(5_000) {
    require(samples.size in 1..PCM_SAMPLE_RATE_HZ * 10)
    val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, PCM_SAMPLE_RATE_HZ, 1).apply {
        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        setInteger(MediaFormat.KEY_BIT_RATE, 32_000)
    }
    val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
    try {
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            writeAudio(samples, codec, muxer)
            muxer.stop()
        } finally {
            muxer.release()
        }
    } finally {
        codec.release()
    }
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(file.path)
        check(extractor.trackCount == 1)
        extractor.selectTrack(0)
        check(extractor.sampleSize > 0)
    } finally {
        extractor.release()
    }
}

private suspend fun writeAudio(samples: ShortArray, codec: MediaCodec, muxer: MediaMuxer) {
    var offset = 0
    var inputDone = false
    var track = -1
    val info = MediaCodec.BufferInfo()
    while (true) {
        currentCoroutineContext().ensureActive()
        if (!inputDone) {
            val index = codec.dequeueInputBuffer(5_000)
            if (index >= 0) {
                val buffer = checkNotNull(codec.getInputBuffer(index))
                buffer.clear()
                val count = minOf(buffer.remaining() / 2, samples.size - offset)
                val timeUs = offset * 1_000_000L / PCM_SAMPLE_RATE_HZ
                inputDone = offset == samples.size
                buffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples, offset, count)
                val flags = if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                codec.queueInputBuffer(index, 0, count * 2, timeUs, flags)
                offset += count
            }
        }
        val output = codec.dequeueOutputBuffer(info, 5_000)
        if (output == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            track = muxer.addTrack(codec.outputFormat)
            muxer.start()
        } else if (output >= 0) {
            try {
                if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    muxer.writeSampleData(track, checkNotNull(codec.getOutputBuffer(output)), info)
                }
            } finally {
                codec.releaseOutputBuffer(output, false)
            }
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
        }
    }
}
