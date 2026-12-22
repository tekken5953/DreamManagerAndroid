package app.yourdreamandroid.audio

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
    // 로그를 취하기 전에 하한을 두어 무음을 -120 dBFS로 표시한다.
    return 20.0 * log10((rms / 32768.0).coerceAtLeast(1e-6))
}
