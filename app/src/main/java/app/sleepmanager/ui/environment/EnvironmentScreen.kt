package app.sleepmanager.ui.environment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sleepmanager.R
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.ui.theme.NightHeading

@Composable
internal fun EnvironmentScreen(
    state: EnvironmentUiState,
    onMeasure: (Boolean) -> Unit,
    onContinueToEnvironment: () -> Unit,
    onAdvance: (Boolean) -> Unit,
    onCancelMeasurement: () -> Unit,
    onCancelInputCheck: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    savedCalibration: Calibration? = null,
    onSave: () -> Unit = {},
    onRestart: () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NightHeading(stringResource(R.string.environment_title), R.drawable.ic_tune,
            onBack = onClose,
            backEnabled = state.saveStatus != CalibrationSaveStatus.Saving)
        if (savedCalibration != null && state.observedRoute?.let { it != savedCalibration.inputRoute } == true) {
            Text(stringResource(R.string.environment_recalibrate), color = MaterialTheme.colorScheme.error)
        }
        if (state.inputCheckPending) {
            Text(stringResource(R.string.environment_preparation), style = MaterialTheme.typography.titleLarge)
            InputCheckContent(state, onMeasure, onCancelInputCheck, onContinueToEnvironment)
            return@Column
        }
        val stage = state.stage
        StageProgress(stage)
        if (stage == null) {
            CalibrationResultContent(state, onSave, onClose)
            return@Column
        }

        Text(
            stringResource(R.string.environment_step, stage.ordinal + 1, EnvironmentStage.entries.size, stringResource(stage.title)),
            style = MaterialTheme.typography.titleLarge,
        )
        StageMeasurementContent(state, stage, onMeasure, onAdvance, onCancelMeasurement, onRestart)
    }
}
