package app.yourdreamandroid.audio

import app.yourdreamandroid.domain.audio.PCM16_SCALE
import app.yourdreamandroid.domain.audio.MIN_DBFS
import kotlin.math.log10
import kotlin.math.sqrt

/** 보정되지 않은 디지털 신호의 상대 크기를 계산한다. 절대 음압은 아니다. */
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
