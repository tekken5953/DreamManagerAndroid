package app.yourdreamandroid.ui.environment

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.yourdreamandroid.R
import app.yourdreamandroid.domain.calibration.LevelSummary
import app.yourdreamandroid.ui.theme.NightPanel

@Composable
internal fun StageSummary(summary: LevelSummary) {
    NightPanel {
        Text(stringResource(R.string.environment_stage_stats, summary.medianDbfs, summary.p90Dbfs),
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun StageProgress(stage: EnvironmentStage?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        EnvironmentStage.entries.forEach { step ->
            val color by animateColorAsState(
                targetValue = when {
                    stage == null || step.ordinal < stage.ordinal -> MaterialTheme.colorScheme.tertiary
                    step == stage -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant
                }, animationSpec = tween(220), label = "stageProgress",
            )
            Box(Modifier.weight(1f).height(5.dp).background(color, CircleShape))
        }
    }
}

@Composable
internal fun MeasurementProgress(frames: Int, total: Int) {
    val fraction = (frames.toFloat() / total).coerceIn(0f, 1f)
    val progress = animateFloatAsState(fraction, animationSpec = tween(120), label = "measurementProgress")
    LinearProgressIndicator(progress = { progress.value }, modifier = Modifier.fillMaxWidth().height(8.dp),
        color = MaterialTheme.colorScheme.tertiary, trackColor = MaterialTheme.colorScheme.outlineVariant)
    Text(stringResource(R.string.environment_progress_percent, (fraction * 100).toInt()),
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
}
