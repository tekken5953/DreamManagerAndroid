package app.yourdreamandroid.ui.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import app.yourdreamandroid.domain.calibration.SplReference
import app.yourdreamandroid.domain.session.RecordingMonitor
import app.yourdreamandroid.domain.session.SessionState
import app.yourdreamandroid.ui.theme.YourDreamAndroidTheme
import org.junit.Rule
import org.junit.Test

class RecordingSplScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun showsRelativeLevelAndOptionalEstimate() {
        var reference by mutableStateOf<SplReference?>(null)
        var monitor by mutableStateOf(RecordingMonitor(100, listOf(-52.6)))
        compose.setContent {
            YourDreamAndroidTheme {
                RecordingScreen(SessionState.Recording, monitor, PermissionAccess.Granted, {}, {}, {},
                    RecordLoad.Loading, splReference = reference)
            }
        }
        compose.onNodeWithText("-52.6 dBFS", substring = true).assertExists()
        compose.onNodeWithText("(음압 보정 필요)", substring = true).assertExists()
        compose.runOnIdle { reference = SplReference.from(-52.6, 35.0) }
        compose.onNodeWithText("(약 35.0 dB SPL)", substring = true).assertExists()
        compose.runOnIdle { monitor = RecordingMonitor(200, listOf(-120.0)) }
        compose.onNodeWithText("(음압 추정 불가)", substring = true).assertExists()
    }
}
