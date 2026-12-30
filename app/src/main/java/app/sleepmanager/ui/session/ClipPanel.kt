package app.sleepmanager.ui.session

import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sleepmanager.R
import app.sleepmanager.domain.detection.NoiseType
import app.sleepmanager.ui.theme.NightPanel
import app.sleepmanager.ui.theme.NightDialog

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClipPanel(result: SessionResult, playback: ClipPlayback) {
    val state by playback.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var filter by rememberSaveable(result.session.id) { mutableStateOf<NoiseType?>(null) }
    val visible = result.clips.filtered(filter)
    var deleting by remember(result.session.id) { mutableStateOf<ClipItem?>(null) }
    DisposableEffect(result.session.id, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) playback.stop()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            playback.stop()
        }
    }
    LaunchedEffect(result.clips, state.name) {
        if (state.name != null && result.clips.none { it.clip.fileName == state.name }) playback.stop()
    }
    deleting?.let { item ->
        NightDialog(
            onDismissRequest = { deleting = null },
            title = stringResource(R.string.clip_numbered_delete, clipTitle(item)),
            icon = R.drawable.ic_trash,
            confirmLabel = stringResource(R.string.history_delete_action),
            onConfirm = { deleting = null; playback.delete(item) },
            dismissLabel = stringResource(R.string.history_cancel),
            destructive = true,
        ) {
            Text(stringResource(R.string.clip_delete_confirm))
        }
    }
    NightPanel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_play), null, Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.tertiary)
                Text(stringResource(R.string.clip_list_count, visible.size),
                    style = MaterialTheme.typography.titleLarge)
            }
            Text(stringResource(R.string.clip_total_size, Formatter.formatFileSize(LocalContext.current, result.totalClipBytes)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End)
        }
        if (result.clips.isEmpty()) {
            Text(stringResource(if (result.session.clipsEnabled) R.string.clip_list_empty else R.string.clip_list_disabled))
        } else {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val filters = listOf(null) + NoiseType.entries
                for (type in filters) {
                    FilterChip(selected = filter == type, onClick = { playback.stop(); filter = type },
                        label = { Text(stringResource(clipFilterLabel(type))) })
                }
            }
            if (visible.isEmpty()) Text(stringResource(R.string.clip_list_empty))
            Column {
                for (item in visible) {
                    key(item.clip.fileName) {
                        HorizontalDivider()
                        ClipRow(item, state, playback, onDelete = { deleting = item })
                    }
                }
            }
        }
        if (state.failed) Text(stringResource(R.string.clip_action_failed), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ClipRow(
    item: ClipItem,
    state: ClipPlaybackState,
    playback: ClipPlayback,
    onDelete: () -> Unit,
) {
    val clip = item.clip
    val playing = state.name == clip.fileName && state.playing
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledIconButton(
            onClick = { playback.toggle(item) },
            enabled = state.deleting == null,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.primaryContainer, contentColor = colors.primary),
        ) {
            Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                stringResource(if (playing) R.string.clip_pause else R.string.clip_play))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(clipTitle(item), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.clip_summary, recordingTime(clip.startMs, R.string.clip_time),
                (clip.audioEndMs - clip.audioStartMs) / 1000.0),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        IconButton(onClick = onDelete, enabled = state.deleting == null) {
            Icon(painterResource(R.drawable.ic_trash), stringResource(R.string.clip_delete),
                tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun clipTitle(item: ClipItem) = stringResource(R.string.clip_numbered_title,
    stringResource(clipTypeLabel(item.type)), item.clip.number)

private fun clipFilterLabel(type: NoiseType?) = when (type) {
    null -> R.string.clip_filter_all
    NoiseType.SUSPECTED_SNORING -> R.string.clip_filter_snoring
    NoiseType.SUSPECTED_SLEEP_TALKING -> R.string.clip_filter_speech
    NoiseType.UNCLASSIFIED -> R.string.clip_filter_unknown
}

private fun clipTypeLabel(type: NoiseType) = when (type) {
    NoiseType.SUSPECTED_SNORING -> R.string.clip_type_snoring
    NoiseType.SUSPECTED_SLEEP_TALKING -> R.string.clip_type_speech
    NoiseType.UNCLASSIFIED -> R.string.clip_type_unknown
}
