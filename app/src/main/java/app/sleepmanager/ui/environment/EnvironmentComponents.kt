package app.sleepmanager.ui.environment

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.domain.calibration.LevelSummary
import app.sleepmanager.ui.theme.NightPanel

@Composable
internal fun EnvironmentSetupProgress(state: EnvironmentUiState) {
    val current = when {
        state.inputCheckPending -> 0
        state.stage != null -> 1
        else -> 2
    }
    val colors = MaterialTheme.colorScheme
    val steps = listOf(R.string.environment_flow_input, R.string.environment_flow_measurement,
        R.string.environment_flow_complete)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        steps.forEachIndexed { index, label ->
            if (index > 0) {
                Icon(painterResource(R.drawable.ic_arrow_right), contentDescription = null,
                    modifier = Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            }
            Text(stringResource(label), modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                fontWeight = if (index == current) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    index == current -> colors.primary
                    index < current -> colors.tertiary
                    else -> colors.onSurfaceVariant
                })
        }
    }
}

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
internal fun MeasurementProgress(reading: EnvironmentReading.Measuring) {
    val fraction = (reading.frames.toFloat() / reading.total).coerceIn(0f, 1f)
    val progress = animateFloatAsState(fraction, animationSpec = tween(120), label = "measurementProgress")
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.environment_remaining_seconds, reading.remainingSeconds),
            color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.headlineSmall)
        LinearProgressIndicator(progress = { progress.value }, modifier = Modifier.fillMaxWidth().height(8.dp),
            color = MaterialTheme.colorScheme.tertiary, trackColor = MaterialTheme.colorScheme.outlineVariant)
    }
}
