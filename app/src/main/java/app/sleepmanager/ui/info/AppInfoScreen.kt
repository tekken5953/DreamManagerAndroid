package app.sleepmanager.ui.info

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sleepmanager.R
import app.sleepmanager.ui.theme.NightHeading
import app.sleepmanager.ui.theme.NightOutlinedButton
import app.sleepmanager.ui.theme.NightPanel

private enum class InfoPage { Overview, Sources, Licenses }

@Composable
internal fun AppInfoScreen(
    viewModel: AppInfoViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenLink: ((String) -> Unit)? = null,
) {
    var page by rememberSaveable { mutableStateOf(InfoPage.Overview) }
    var selected by rememberSaveable { mutableStateOf<InfoDocument?>(null) }
    var linkError by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val openLink: (String) -> Unit = { url ->
        linkError = try {
            (onOpenLink ?: uriHandler::openUri)(url)
            false
        } catch (_: IllegalArgumentException) {
            true
        }
    }
    val back: () -> Unit = {
        linkError = false
        when {
            selected != null -> {
                viewModel.clearDocument()
                selected = null
            }
            page != InfoPage.Overview -> page = InfoPage.Overview
            else -> onClose()
        }
    }
    BackHandler(onBack = back)
    DisposableEffect(viewModel) { onDispose { viewModel.clearDocument() } }
    val document = selected
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val title = document?.title ?: when (page) {
            InfoPage.Overview -> R.string.app_info_title
            InfoPage.Sources -> R.string.app_info_sources
            InfoPage.Licenses -> R.string.app_info_licenses
        }
        NightHeading(stringResource(title), onBack = back)
        if (document != null) {
            LicenseDocumentContent(viewModel, document)
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (page) {
                    InfoPage.Overview -> {
                        NightPanel {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.app_info_version, viewModel.versionName),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        NightOutlinedButton(stringResource(R.string.app_info_sources), { page = InfoPage.Sources }, R.drawable.ic_arrow_right)
                        NightOutlinedButton(stringResource(R.string.app_info_licenses), { page = InfoPage.Licenses }, R.drawable.ic_arrow_right)
                    }
                    InfoPage.Sources -> SourcesContent(openLink) { selected = InfoDocument.Evaluation }
                    InfoPage.Licenses -> {
                        Text(stringResource(R.string.app_info_license_notice), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                        listOf(InfoDocument.Yamnet, InfoDocument.Pretendard, InfoDocument.Libraries).forEach { item ->
                            NightOutlinedButton(stringResource(item.title), { selected = item }, R.drawable.ic_arrow_right)
                        }
                        NightPanel {
                            Text(stringResource(R.string.app_info_sdk_terms), style = MaterialTheme.typography.titleMedium)
                            SourceLink(R.string.app_info_android_sdk, "https://developer.android.com/studio/terms.html", openLink)
                            SourceLink(R.string.app_info_play_core, "https://developer.android.com/guide/playcore", openLink)
                        }
                    }
                }
                if (linkError) Text(stringResource(R.string.app_info_link_error), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SourcesContent(onOpenLink: (String) -> Unit, onOpenEvaluation: () -> Unit) {
    NightPanel {
        Text(stringResource(R.string.app_info_yamnet_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.app_info_yamnet_description))
        SourceLink(R.string.app_info_yamnet_source, "https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet", onOpenLink)
        SourceLink(R.string.app_info_audioset_source, "https://research.google.com/audioset/", onOpenLink)
    }
    NightPanel {
        Text(stringResource(R.string.app_info_pretendard_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.app_info_pretendard_description))
        SourceLink(R.string.app_info_pretendard_source, "https://github.com/orioncactus/pretendard/releases/tag/v1.3.9", onOpenLink)
    }
    NightPanel {
        Text(stringResource(R.string.app_info_evaluation_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.app_info_evaluation_description))
        Text(stringResource(R.string.app_info_freesound_credit), style = MaterialTheme.typography.bodySmall)
        SourceLink(R.string.app_info_freesound_source, "https://freesound.org/people/naturenotesuk/sounds/761638/", onOpenLink)
        SourceLink(R.string.app_info_ccby_source, "https://creativecommons.org/licenses/by/4.0/", onOpenLink)
        NightOutlinedButton(stringResource(R.string.app_info_evaluation_sources), onOpenEvaluation, R.drawable.ic_arrow_right)
    }
}

@Composable
private fun SourceLink(@StringRes title: Int, url: String, onOpenLink: (String) -> Unit) {
    TextButton(onClick = { onOpenLink(url) }) { Text(stringResource(title)) }
}

@Composable
private fun LicenseDocumentContent(viewModel: AppInfoViewModel, selected: InfoDocument) {
    val state by viewModel.document.collectAsStateWithLifecycle()
    LaunchedEffect(selected) { viewModel.load(selected) }
    when (val current = state) {
        is InfoDocumentState.Loaded -> if (current.document == selected) {
            SelectionContainer {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(current.paragraphs) { paragraph -> Text(paragraph, style = MaterialTheme.typography.bodySmall) }
                }
            }
        } else Text(stringResource(R.string.app_info_loading))
        is InfoDocumentState.Failed -> if (current.document == selected) {
            Text(stringResource(R.string.app_info_document_error), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { viewModel.load(selected) }) { Text(stringResource(R.string.environment_retry)) }
        } else Text(stringResource(R.string.app_info_loading))
        else -> Text(stringResource(R.string.app_info_loading))
    }
}
