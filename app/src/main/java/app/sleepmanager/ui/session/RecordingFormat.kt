package app.sleepmanager.ui.session

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.sleepmanager.R
import app.sleepmanager.data.RecordingStatus
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit

@Composable
internal fun recordingTime(ms: Long, @StringRes format: Int): String {
    val seconds = TimeUnit.MILLISECONDS.toSeconds(ms)
    return stringResource(format, seconds / 3600, seconds / 60 % 60, seconds % 60)
}

internal fun recordingDate(timestamp: Long) = DateFormat.getDateTimeInstance().format(Date(timestamp))

@Composable
internal fun duration(ms: Long) = recordingTime(ms, R.string.statistics_time)

@Composable
internal fun historyDuration(ms: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
    return when {
        minutes >= 60 -> stringResource(R.string.history_hours, minutes / 60, minutes % 60)
        minutes > 0 -> stringResource(R.string.history_minutes, minutes)
        else -> stringResource(R.string.history_seconds, TimeUnit.MILLISECONDS.toSeconds(ms))
    }
}

@Composable
internal fun recordingStatus(status: String) = stringResource(when (status) {
    RecordingStatus.COMPLETED -> R.string.session_completed
    RecordingStatus.INTERRUPTED -> R.string.history_interrupted
    RecordingStatus.ERROR -> R.string.session_error
    else -> R.string.history_unknown
})

@Composable
internal fun statusColor(status: String) = when (status) {
    RecordingStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
    RecordingStatus.ERROR -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.secondary
}
