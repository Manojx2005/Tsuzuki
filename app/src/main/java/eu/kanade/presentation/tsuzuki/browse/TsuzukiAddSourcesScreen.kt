package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillRow
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionScreenState
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.extension.NovelExtensionsViewModel
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.ui.res.stringResource as androidString

internal class TsuzukiAddSourcesScreen(private val media: BrowseMedia) : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var query by rememberSaveable { mutableStateOf<String?>(null) }
        val tokens = TsuzukiTheme.tokens
        Scaffold(
            modifier = Modifier.tsuzukiBackground(tokens),
            containerColor = Color.Transparent,
            topBar = {
                SearchToolbar(
                    searchQuery = query,
                    onChangeSearchQuery = { query = it },
                    titleContent = {
                        Text(
                            tsuzukiMenuLabel(androidString(R.string.tsz_setup_choose_sources)),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    },
                    navigateUp = { if (query == null) navigator.pop() else query = null },
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                AddSourceCatalogue(media, query.orEmpty())
            }
        }
    }
}

@Composable
internal fun AddSourceCatalogue(media: BrowseMedia, query: String = "") {
    when (media) {
        BrowseMedia.NOVELS -> {
            val model = viewModel<NovelExtensionsViewModel>(key = "install-novels") {
                NovelExtensionsViewModel(includeAllLanguages = true)
            }
            val state by model.state.collectAsState()
            InstallSourceList(state, query) { extension ->
                when (extension) {
                    is Extension.JsPlugin -> model.installJsPlugin(extension)
                    is Extension.Available -> model.installExtension(extension)
                    else -> Unit
                }
            }
        }
        BrowseMedia.MANGA -> {
            val model = viewModel<ExtensionsViewModel>(key = "install-manga") {
                ExtensionsViewModel(includeAllLanguages = true)
            }
            val state by model.state.collectAsState()
            InstallSourceList(state, query) { extension ->
                if (extension is Extension.Available) model.installExtension(extension)
            }
        }
        BrowseMedia.ANIME -> {
            val repos by rememberAnimeBrowseRepos()
            val tab = animeExtensionsTab(repos, query, sourceSetup = true)
            val snackbar = remember { SnackbarHostState() }
            tab.content(PaddingValues(0.dp), snackbar)
        }
    }
}

private data class SourcesToInstall(
    val rows: List<ExtensionUiModel.Item> = emptyList(),
    val languageCounts: Map<String, Int> = emptyMap(),
    val total: Int = 0,
)

internal fun initialSourceLanguage(deviceLanguage: String, available: Set<String>): String? =
    deviceLanguage.takeIf { it in available }

@Composable
private fun InstallSourceList(state: ExtensionScreenState, query: String, install: (Extension) -> Unit) {
    val context = LocalContext.current
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language.orEmpty()
    val sources by produceState(SourcesToInstall(), state.items, query) {
        value = withContext(Dispatchers.Default) {
            val available = state.items.values.flatten().filter { item ->
                item.extension is Extension.Available ||
                    (item.extension as? Extension.JsPlugin)?.isInstalled == false
            }.distinctBy { it.extension.pkgName }
            val counts = available.mapNotNull { it.extension.lang }.groupingBy { it }.eachCount()
            val rows = available.filter { it.extension.name.contains(query.trim(), ignoreCase = true) }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.extension.name })
            SourcesToInstall(rows, counts, available.size)
        }
    }
    val locale = initialSourceLanguage(language, sources.languageCounts.keys)
    val languages = remember(sources.languageCounts, language) {
        sources.languageCounts.keys.sortedWith(compareBy<String> { it != language }.thenBy { it }) +
            listOf<String?>(null)
    }
    var chosenLanguage by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = when {
        chosenLanguage == "" -> null
        chosenLanguage in sources.languageCounts -> chosenLanguage
        else -> locale
    }
    val visible by produceState(emptyList<ExtensionUiModel.Item>(), sources.rows, selected) {
        value = withContext(Dispatchers.Default) {
            sources.rows.filter { selected == null || it.extension.lang == selected }
        }
    }
    if (sources.languageCounts.isNotEmpty()) {
        TsuzukiPillRow(
            labels = languages.map {
                it?.let { lang -> LocaleHelper.getSourceDisplayName(lang, context) }
                    ?: stringResource(MR.strings.all)
            },
            counts = languages.map { languageKey ->
                languageKey?.let(sources.languageCounts::get) ?: sources.total
            },
            selected = languages.indexOf(selected),
            onClick = { chosenLanguage = languages[it].orEmpty() },
        )
    }
    if (visible.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
            if (state.isLoading) {
                CircularProgressIndicator()
            } else {
                Text(stringResource(MR.strings.no_results_found), color = TsuzukiTheme.tokens.mutedText)
            }
        }
    } else {
        FastScrollLazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(visible, key = { it.extension.pkgName }) { item ->
                val tokens = TsuzukiTheme.tokens
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(
                            enabled = item.installStep.isCompleted() && item.installStep != InstallStep.Installed,
                            role = Role.Button,
                        ) {
                            install(item.extension)
                        }
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        tsuzukiMenuLabel(item.extension.name.take(1)),
                        color = tokens.mutedText,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        tsuzukiMenuLabel(item.extension.name),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.dotOn,
                    )
                    if (item.installStep.isCompleted() && item.installStep != InstallStep.Installed) {
                        Icon(Icons.Outlined.Download, stringResource(MR.strings.manga_download), tint = tokens.accent)
                    } else if (!item.installStep.isCompleted()) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}
