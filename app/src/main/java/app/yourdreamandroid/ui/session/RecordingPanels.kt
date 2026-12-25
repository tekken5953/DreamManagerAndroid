package app.yourdreamandroid.ui.session

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.R
import app.yourdreamandroid.domain.audio.MAX_DBFS
import app.yourdreamandroid.domain.audio.MIN_DBFS
import app.yourdreamandroid.domain.session.RecordingMonitor
import app.yourdreamandroid.domain.session.SessionState
import app.yourdreamandroid.domain.calibration.SplReference
import app.yourdreamandroid.ui.theme.NightButton
import app.yourdreamandroid.ui.theme.NightPanel

@Composable
internal fun RecordingControls(
    state: SessionState,
    monitor: RecordingMonitor,
    onStart: (() -> Unit)?,
    onStop: () -> Unit,
) {
    NightPanel {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state == SessionState.Recording) LiveSignal(monitor.levels.lastOrNull())
                Text(stringResource(R.string.recording_elapsed), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleSmall)
            }
            Text(recordingTime(monitor.elapsedMs, R.string.recording_timer),
                style = MaterialTheme.typography.displaySmall)
            if (state == SessionState.Ready) {
                NightButton(stringResource(R.string.recording_start), { onStart?.invoke() }, R.drawable.ic_microphone,
                    enabled = onStart != null)
            } else {
                NightButton(
                    stringResource(if (state == SessionState.Stopping) R.string.session_stopping else R.string.session_stop),
                    onStop, R.drawable.ic_stop, enabled = state == SessionState.Recording, destructive = true,
                )
            }
        }
    }
}

@Composable
internal fun RecordingLevelPanel(state: SessionState, monitor: RecordingMonitor, splReference: SplReference?) {
    NightPanel {
        Text(stringResource(R.string.recording_graph_title), style = MaterialTheme.typography.titleMedium)
        val latest = monitor.levels.lastOrNull()
        if (latest == null) {
            Text(stringResource(if (state == SessionState.Ready) R.string.recording_ready_notice else R.string.recording_graph_waiting),
                style = MaterialTheme.typography.headlineSmall)
        } else {
            val primary = stringResource(R.string.recording_level, latest)
            val estimated = splReference?.estimate(latest)
            val secondary = when {
                splReference == null -> stringResource(R.string.recording_spl_required)
                estimated == null -> stringResource(R.string.recording_spl_unavailable)
                else -> stringResource(R.string.recording_spl_estimated, estimated)
            }
            val secondaryStyle = SpanStyle(fontSize = MaterialTheme.typography.bodySmall.fontSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(buildAnnotatedString {
                append(primary)
                append("  ")
                withStyle(secondaryStyle) { append(secondary) }
            }, style = MaterialTheme.typography.headlineSmall)
        }
        DecibelGraph(monitor.levels)
        Text(stringResource(R.string.recording_graph_window), color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun LiveSignal(dbfs: Double?) {
    val amplitude = animateFloatAsState(
        targetValue = (((dbfs ?: MIN_DBFS) - MIN_DBFS) / (MAX_DBFS - MIN_DBFS)).coerceIn(0.0, 1.0).toFloat(),
        animationSpec = tween(100), label = "liveSignal",
    )
    val color = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.size(24.dp, 20.dp)) {
        val heights = listOf(0.35f, 0.7f, 1f, 0.55f, 0.3f)
        heights.forEachIndexed { index, factor ->
            val height = size.height * (0.18f + amplitude.value * 0.82f) * factor
            val x = size.width * (index + 0.5f) / heights.size
            drawLine(color, Offset(x, (size.height - height) / 2), Offset(x, (size.height + height) / 2),
                strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun DecibelGraph(levels: List<Double>) {
    val line = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val axis = MaterialTheme.colorScheme.onSurfaceVariant
    val description = stringResource(R.string.recording_graph_description)
    Row(Modifier.fillMaxWidth().height(144.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Text("0", color = axis, style = MaterialTheme.typography.labelSmall)
            Text("−60", color = axis, style = MaterialTheme.typography.labelSmall)
            Text("−120", color = axis, style = MaterialTheme.typography.labelSmall)
        }
        Canvas(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = description }) {
            for (fraction in listOf(0f, 0.5f, 1f)) {
                val y = size.height * fraction
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            val step = size.width / (RecordingMonitor.HISTORY_SIZE - 1)
            // 초기 측정값이 부족한 구간에서는 최신 데이터가 그래프 오른쪽에 위치하도록 한다.
            val start = RecordingMonitor.HISTORY_SIZE - levels.size
            val path = Path()
            var latest = Offset.Zero
            levels.forEachIndexed { index, level ->
                val x = (start + index) * step
                val y = ((MAX_DBFS - level.coerceIn(MIN_DBFS, MAX_DBFS)) / (MAX_DBFS - MIN_DBFS)).toFloat() * size.height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                latest = Offset(x, y)
            }
            if (levels.isNotEmpty()) {
                val area = Path().apply {
                    addPath(path)
                    lineTo(latest.x, size.height)
                    lineTo(start * step, size.height)
                    close()
                }
                drawPath(area, brush = Brush.verticalGradient(listOf(line.copy(alpha = 0.28f), line.copy(alpha = 0.02f))))
                drawPath(path, line, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(line, 3.dp.toPx(), latest)
            }
        }
    }
}
