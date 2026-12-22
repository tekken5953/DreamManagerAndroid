package app.yourdreamandroid.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.R
import app.yourdreamandroid.domain.session.SessionState

@Composable
fun SessionScreen(
    state: SessionState,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = when (state) {
        SessionState.Ready -> R.string.session_ready
        SessionState.Recording -> R.string.session_recording
        SessionState.Paused -> R.string.session_paused
        SessionState.Stopping -> R.string.session_stopping
        SessionState.Completed -> R.string.session_completed
        SessionState.Error -> R.string.session_error
    }

    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(stringResource(status), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.session_preview_notice))
        Button(
            onClick = onStart,
            enabled = state.canStart,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.session_start))
        }
    }
}
