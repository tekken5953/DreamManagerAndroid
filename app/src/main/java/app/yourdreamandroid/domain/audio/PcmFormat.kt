package app.yourdreamandroid.domain.audio

/** 캡처, 보정, 추론과 표시에서 공유하는 PCM의 단위와 범위. */
internal const val PCM_SAMPLE_RATE_HZ = 16_000
internal const val PCM_FRAMES_PER_SECOND = 10
internal const val PCM_FRAME_DURATION_MS = 1_000L / PCM_FRAMES_PER_SECOND
internal const val PCM16_SCALE = 32768.0
internal const val MIN_DBFS = -120.0
internal const val MAX_DBFS = 0.0
