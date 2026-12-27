package app.sleepmanager.ui.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import app.sleepmanager.R
import app.sleepmanager.domain.session.RecordingMonitor
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.ui.theme.SleepManagerTheme
import org.junit.Rule
import org.junit.Test

class RecordingLevelScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun showsRelativeLevelAndDbfsExplanation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var monitor by mutableStateOf(RecordingMonitor(100, listOf(-52.6)))
        compose.setContent {
            SleepManagerTheme {
                RecordingScreen(SessionState.Recording, monitor, PermissionAccess.Granted, {}, {}, {},
                    RecordLoad.Loading)
            }
        }
        compose.onNodeWithText(context.getString(R.string.recording_level, -52.6)).assertExists()
        compose.onNodeWithText(context.getString(R.string.dbfs_explanation)).assertExists()
        compose.runOnIdle { monitor = RecordingMonitor(200, listOf(-120.0)) }
        compose.onNodeWithText(context.getString(R.string.recording_level, -120.0)).assertExists()
    }
}
