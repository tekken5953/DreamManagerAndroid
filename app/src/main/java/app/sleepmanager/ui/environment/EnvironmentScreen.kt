package app.sleepmanager.ui.environment

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.sleepmanager.R
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.ui.theme.NightHeading
import app.sleepmanager.ui.theme.NightScrollContent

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
    Column(modifier.fillMaxSize()) {
        NightHeading(stringResource(R.string.environment_title), R.drawable.ic_tune,
            onBack = onClose,
            backEnabled = state.saveStatus != CalibrationSaveStatus.Saving)
        NightScrollContent {
            EnvironmentSetupProgress(state)
            if (savedCalibration != null && state.observedRoute?.let { it != savedCalibration.inputRoute } == true) {
                Text(stringResource(R.string.environment_recalibrate), color = MaterialTheme.colorScheme.error)
            }
            if (state.inputCheckPending) {
                InputCheckContent(state, onMeasure, onCancelInputCheck, onContinueToEnvironment)
                return@NightScrollContent
            }
            val stage = state.stage
            StageProgress(stage)
            if (stage == null) {
                CalibrationResultContent(state, onSave, onClose)
                return@NightScrollContent
            }

            Text(
                stringResource(R.string.environment_step, stage.ordinal + 1, EnvironmentStage.entries.size, stringResource(stage.title)),
                style = MaterialTheme.typography.titleLarge,
            )
            StageMeasurementContent(state, stage, onMeasure, onAdvance, onCancelMeasurement, onRestart)
        }
    }
}
