package app.yourdreamandroid.domain.session

internal data class RecordingMonitor(
    val elapsedMs: Long = 0,
    val levels: List<Double> = emptyList(),
) {
    fun append(elapsedMs: Long, dbfs: Double) = RecordingMonitor(
        elapsedMs = elapsedMs,
        levels = levels.takeLast(HISTORY_SIZE - 1) + dbfs,
    )

    companion object {
        const val HISTORY_SIZE = 120
    }
}
