package app.yourdreamandroid.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.R
import app.yourdreamandroid.data.RecordingSession
import app.yourdreamandroid.ui.theme.NightHeading

@Composable
internal fun RecordingHistoryScreen(
    history: RecordLoad<List<RecordingSession>>,
    selectedId: String?,
    detail: RecordLoad<SessionResult?>,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    deleteStatus: DeleteStatus = DeleteStatus.Idle,
    onDelete: (String) -> Unit = {},
) {
    var confirmDelete by rememberSaveable(selectedId) { mutableStateOf(false) }
    if (confirmDelete && selectedId != null) {
        DeleteRecordDialog(onConfirm = { confirmDelete = false; onDelete(selectedId) }, onDismiss = { confirmDelete = false })
    }
    LazyColumn(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            NightHeading(stringResource(if (selectedId == null) R.string.history_title else R.string.history_detail),
                R.drawable.ic_history, onBack = onBack, backEnabled = deleteStatus != DeleteStatus.Deleting)
        }
        if (selectedId != null) {
            item {
                HistoryDetailContent(detail, selectedId, deleteStatus) { confirmDelete = true }
            }
        } else {
            historyItems(history, onSelect)
        }
    }
}
