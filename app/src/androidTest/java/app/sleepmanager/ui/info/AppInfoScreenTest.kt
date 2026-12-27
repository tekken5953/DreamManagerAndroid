package app.sleepmanager.ui.info

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import app.sleepmanager.R
import app.sleepmanager.ui.session.SessionScreen
import app.sleepmanager.ui.theme.SleepManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppInfoScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun opensSourcesAndOfflineLicensesAndReturnsHome() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val model = AppInfoViewModel(context.applicationContext as Application)
        var infoVisible by mutableStateOf(false)
        var openedLink: String? = null
        compose.setContent {
            SleepManagerTheme {
                if (infoVisible) {
                    AppInfoScreen(model, onClose = { infoVisible = false }, onOpenLink = { openedLink = it })
                } else {
                    SessionScreen({}, {}, {}, onAppInfo = { infoVisible = true })
                }
            }
        }

        fun click(id: Int) = compose.onNodeWithText(context.getString(id)).performScrollTo().performClick()
        fun back() = compose.onNodeWithContentDescription(context.getString(R.string.history_back)).performClick()

        click(R.string.app_info_title)
        compose.onNodeWithText(context.getString(R.string.app_info_version, model.versionName)).assertExists()
        click(R.string.app_info_sources)
        click(R.string.app_info_yamnet_source)
        compose.runOnIdle { assertEquals("https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet", openedLink) }
        click(R.string.app_info_evaluation_sources)
        compose.waitUntil(5_000) { (model.document.value as? InfoDocumentState.Loaded)?.document == InfoDocument.Evaluation }
        compose.runOnIdle { assertTrue((model.document.value as InfoDocumentState.Loaded).paragraphs.any { it.contains("naturenotesuk") }) }
        back()
        back()
        click(R.string.app_info_licenses)
        click(R.string.app_info_yamnet_license)
        compose.waitUntil(5_000) { (model.document.value as? InfoDocumentState.Loaded)?.document == InfoDocument.Yamnet }
        compose.onNodeWithText("Version 2.0, January 2004", substring = true).assertExists()
        back()
        click(R.string.app_info_pretendard_license)
        compose.waitUntil(5_000) { (model.document.value as? InfoDocumentState.Loaded)?.document == InfoDocument.Pretendard }
        compose.onNodeWithText("Kil Hyung-jin", substring = true).assertExists()
        back()
        click(R.string.app_info_library_notices)
        compose.waitUntil(5_000) { (model.document.value as? InfoDocumentState.Loaded)?.document == InfoDocument.Libraries }
        compose.runOnIdle { assertTrue((model.document.value as InfoDocumentState.Loaded).paragraphs.any { it.contains("com.google.mediapipe:tasks-audio") }) }
        back()
        back()
        back()
        compose.onNodeWithText(context.getString(R.string.app_info_title)).assertExists()
        compose.runOnIdle { assertTrue(!infoVisible) }
    }
}
