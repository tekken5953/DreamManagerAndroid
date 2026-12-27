package app.sleepmanager.ui.info

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sleepmanager.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class InfoDocument(@get:StringRes val title: Int, val assetPath: String) {
    Yamnet(R.string.app_info_yamnet_license, "yamnet/LICENSE.txt"),
    Pretendard(R.string.app_info_pretendard_license, "licenses/Pretendard-OFL.txt"),
    Libraries(R.string.app_info_library_notices, "licenses/ThirdPartyNotices.txt"),
    Evaluation(R.string.app_info_evaluation_sources, "licenses/EvaluationSources.txt"),
}

internal sealed interface InfoDocumentState {
    data object Idle : InfoDocumentState
    data class Loading(val document: InfoDocument) : InfoDocumentState
    data class Loaded(val document: InfoDocument, val paragraphs: List<String>) : InfoDocumentState
    data class Failed(val document: InfoDocument) : InfoDocumentState
}

internal class AppInfoViewModel(application: Application) : AndroidViewModel(application) {
    @Suppress("DEPRECATION")
    val versionName = application.packageManager.getPackageInfo(application.packageName, 0).versionName.orEmpty()

    private val mutableDocument = MutableStateFlow<InfoDocumentState>(InfoDocumentState.Idle)
    val document = mutableDocument.asStateFlow()
    private var loading: Job? = null

    fun load(document: InfoDocument) {
        loading?.cancel()
        mutableDocument.value = InfoDocumentState.Loading(document)
        loading = viewModelScope.launch {
            mutableDocument.value = try {
                val paragraphs = withContext(Dispatchers.IO) {
                    getApplication<Application>().assets.open(document.assetPath).bufferedReader().use { reader ->
                        reader.readText().trim().split(Regex("\\r?\\n\\s*\\r?\\n"))
                    }
                }
                InfoDocumentState.Loaded(document, paragraphs)
            } catch (_: IOException) {
                InfoDocumentState.Failed(document)
            }
        }
    }

    fun clearDocument() {
        loading?.cancel()
        loading = null
        mutableDocument.value = InfoDocumentState.Idle
    }
}
