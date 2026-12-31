package app.sleepmanager.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.data.RecordingSession
import app.sleepmanager.ui.theme.NightHeading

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
    clips: @Composable (SessionResult) -> Unit = {},
    listTitle: String = stringResource(R.string.history_title),
) {
    var confirmDelete by rememberSaveable(selectedId) { mutableStateOf(false) }
    if (confirmDelete && selectedId != null) {
        DeleteRecordDialog(onConfirm = { confirmDelete = false; onDelete(selectedId) }, onDismiss = { confirmDelete = false })
    }
    val result = (detail as? RecordLoad.Loaded)?.value
    val selectedResult = result?.takeIf { it.session.id == selectedId }
    Column(modifier.fillMaxSize()) {
        if (selectedId != null) {
            NightHeading(stringResource(R.string.history_detail), R.drawable.ic_history,
                onBack = onBack, backEnabled = deleteStatus != DeleteStatus.Deleting,
                trailing = {
                    HistoryDeleteButton(selectedResult != null && deleteStatus != DeleteStatus.Deleting) { confirmDelete = true }
                })
            if (selectedResult != null && deleteStatus == DeleteStatus.Failed) {
                Text(stringResource(R.string.history_delete_error), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
        } else {
            NightHeading(listTitle, R.drawable.ic_history,
                onBack = onBack, backEnabled = deleteStatus != DeleteStatus.Deleting)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (selectedId != null) {
                item(key = selectedId) {
                    ResultContent(if (result != null && selectedResult == null) RecordLoad.Loading else detail,
                        historyDetail = true,
                        clips = { if (deleteStatus != DeleteStatus.Deleting) clips(it) })
                }
            } else {
                historyItems(history, onSelect)
            }
        }
    }
}
