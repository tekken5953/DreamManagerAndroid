package app.sleepmanager.audio

import app.sleepmanager.domain.audio.PCM16_SCALE
import app.sleepmanager.domain.audio.MIN_DBFS
import kotlin.math.log10
import kotlin.math.sqrt

/** 디지털 신호의 상대 크기를 dBFS로 계산한다. */
internal fun pcm16Dbfs(samples: ShortArray): Double {
    require(samples.isNotEmpty())

    var squaredSum = 0.0
    for (sample in samples) {
        val amplitude = sample.toDouble()
        squaredSum += amplitude * amplitude
    }

    val rms = sqrt(squaredSum / samples.size)
    // 무음의 로그 계산을 피하고 나머지 값도 표시 범위의 하한으로 제한한다.
    if (rms == 0.0) return MIN_DBFS
    return (20.0 * log10(rms / PCM16_SCALE)).coerceAtLeast(MIN_DBFS)
}
