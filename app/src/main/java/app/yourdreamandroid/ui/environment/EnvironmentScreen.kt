package app.yourdreamandroid.ui.environment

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
import app.yourdreamandroid.R
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.ui.theme.NightHeading

@Composable
internal fun EnvironmentScreen(
    state: EnvironmentUiState,
    onMeasure: (Boolean) -> Unit,
    onPrepareInputCheck: () -> Unit,
    onAdvance: (Boolean) -> Unit,
    onCancelMeasurement: () -> Unit,
    onCancelInputCheck: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    savedCalibration: Calibration? = null,
    onSave: (Double?) -> Unit = {},
    onRestart: () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NightHeading(stringResource(R.string.environment_title), R.drawable.ic_tune,
            onBack = onClose, backEnabled = state.saveStatus != CalibrationSaveStatus.Saving)
        if (savedCalibration != null && state.observedRoute?.let { it != savedCalibration.inputRoute } == true) {
            Text(stringResource(R.string.environment_recalibrate), color = MaterialTheme.colorScheme.error)
        }
        val stage = state.stage
        StageProgress(stage)
        if (stage == null) {
            CalibrationResultContent(state, onSave)
            return@Column
        }

        Text(
            stringResource(R.string.environment_step, stage.ordinal + 1, EnvironmentStage.entries.size, stringResource(stage.title)),
            style = MaterialTheme.typography.titleLarge,
        )
        val inputMeasurement = (state.reading as? EnvironmentReading.Measuring)?.takeIf { it.inputCheck }
        val checkingInput = state.reading == EnvironmentReading.InputCheckReady ||
            state.reading == EnvironmentReading.InputCheckCancelling || inputMeasurement != null
        if (checkingInput) {
            InputCheckContent(state, inputMeasurement, onMeasure, onCancelInputCheck, onCancelMeasurement)
            return@Column
        }
        StageMeasurementContent(state, stage, onMeasure, onAdvance, onPrepareInputCheck, onCancelMeasurement, onRestart)
    }
}
