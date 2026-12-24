package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.anime.rememberAnimeDetailsOpener
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SourceHealthStatus
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionScreenState
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.extension.NovelExtensionReposScreen
import eu.kanade.tachiyomi.ui.browse.extension.NovelExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionDetailsScreen
import eu.kanade.tachiyomi.ui.browse.extension.details.SourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.migration.sources.migrateSourceTab
import eu.kanade.tachiyomi.ui.browse.migration.sources.novelMigrateSourceTab
import eu.kanade.tachiyomi.ui.browse.source.SourcesFilterScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.custom.CustomSourcesScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import androidx.compose.ui.res.stringResource as androidString

internal data class AllBrowseSourcesScreen(private val media: BrowseMedia) : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val tokens = TsuzukiTheme.tokens
        val anime = if (media == BrowseMedia.ANIME) rememberAnimeBrowseSources().value else emptyList()
        val sources = rememberBrowseCatalogues(media, anime)
        val pref = remember { Injekt.get<BasePreferences>().downloadedOnly }
        val downloadedOnly by pref.changes().collectAsState(pref.get())
        val last = remember(media) {
            Injekt.get<PreferenceStore>().getLong("tsuzuki_browse_last_${media.name.lowercase()}", -1L)
        }
        var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
        var options by remember { mutableStateOf<BrowseCatalogue?>(null) }
        val selected = sources.firstOrNull { it.id == selectedId }
        fun open(source: BrowseCatalogue) {
            if (!source.local && pref.get()) return
            if (!source.local) last.set(source.id)
            if (source.anime == null) {
                navigator.push(BrowseSourceScreen(source.id, null))
            } else {
                openAnimeCatalogue(context, source.id)
            }
        }
        Column(Modifier.fillMaxSize().tsuzukiBackground(tokens).statusBarsPadding().padding(horizontal = 12.dp)) {
            BrowsePageHeader(androidString(R.string.tsz_browse_your_sources), onBack = { navigator.pop() })
            BrowseHealthSummary(sources) { navigator.push(TsuzukiSourceHealthScreen(media)) }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val split = maxWidth >= 1000.dp
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.weight(1f)) {
                        CatalogueSourceList(
                            sources,
                            onOpen = { source ->
                                if (split && !source.local) {
                                    selectedId = source.id
                                    if (!pref.get()) last.set(source.id)
                                } else {
                                    open(source)
                                }
                            },
                            onOptions = { options = it },
                        )
                    }
                    if (split && selected != null) {
                        val model = viewModel<BrowsePreviewViewModel>()
                        val cache by model.cache.entries.collectAsState()
                        val scope = rememberCoroutineScope()
                        val key = PreviewKey(media, selected.id, false)
                        val preview = cache[key]
                        val openAnime = rememberAnimeDetailsOpener()
                        LaunchedEffect(key, downloadedOnly) {
                            if (!downloadedOnly) model.load(key, selected, false, false)
                        }
                        Column(Modifier.weight(1.4f)) {
                            TextButton(onClick = { open(selected) }, enabled = !downloadedOnly) { Text(selected.name) }
                            CataloguePreviewGrid(
                                preview = preview,
                                downloadedOnly = downloadedOnly,
                                onOpen = {
                                    if (selected.anime != null) openAnime(it.id) else navigator.push(MangaScreen(it.id))
                                },
                                onRetry = { scope.launch { model.load(key, selected, preview?.page != null, true) } },
                                onNext = { scope.launch { model.load(key, selected, true, false) } },
                            )
                        }
                    }
                }
            }
        }
        options?.let { SourceActions(it) { options = null } }
    }
}

@Composable
internal fun CatalogueSourceList(
    sources: List<BrowseCatalogue>,
    onOpen: (BrowseCatalogue) -> Unit,
    onOptions: (BrowseCatalogue) -> Unit,
) {
    val health = rememberSourceHealthRecords()
    val today = LocalDate.now().toEpochDay()
    val featured = remember(sources) { sources.filter { it.pinned || it.local }.sortedBy { !it.local } }
    val ordered = remember(sources) {
        sources.filterNot { it.local || it.pinned }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 600.dp) 2 else 1
        FastScrollLazyVerticalGrid(
            GridCells.Fixed(columns),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(featured, key = { "featured-${it.id}" }) { source ->
                BrowseDirectoryRow(
                    source.name,
                    onClick = { onOpen(source) },
                    onLongClick = { onOptions(source) },
                    health = health[source.healthKey()]?.status(today),
                )
            }
            if (ordered.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    TsuzukiSectionLabel(androidString(R.string.tsz_browse_your_sources))
                }
            }
            items(ordered, key = { it.id }) { source ->
                BrowseDirectoryRow(
                    source.name,
                    onClick = { onOpen(source) },
                    onLongClick = { onOptions(source) },
                    health = health[source.healthKey()]?.status(today),
                )
            }
        }
    }
}

@Composable
internal fun BrowseDirectoryRow(
    name: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    health: SourceHealthStatus? = null,
) {
    val tokens = TsuzukiTheme.tokens
    Row(
        Modifier.fillMaxWidth().then(tsuzukiGroupedTile(first = true, last = true)).heightIn(min = 48.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tsuzukiMenuLabel(name.take(1)), color = tokens.mutedText, style = MaterialTheme.typography.labelLarge)
        Text(
            tsuzukiMenuLabel(name),
            modifier = Modifier.weight(1f),
            color = tokens.dotOn,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (health == SourceHealthStatus.DOWN || health == SourceHealthStatus.SLOW) {
            HealthMark(health)
        }
    }
}

@Composable
internal fun BrowsePageHeader(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(MR.strings.action_webview_back))
        }
        Text(
            tsuzukiMenuLabel(title),
            Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall,
            color = TsuzukiTheme.tokens.dotOn,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

internal data class ManageSourcesScreen(
    private val initialMedia: BrowseMedia,
    private val allMedia: List<BrowseMedia>,
) : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val manga = viewModel<ExtensionsViewModel>()
        val novels = viewModel<NovelExtensionsViewModel>()
        val mangaState by manga.state.collectAsState()
        val novelState by novels.state.collectAsState()
        var media by rememberSaveable { mutableStateOf(initialMedia) }
        var query by rememberSaveable { mutableStateOf<String?>(null) }
        var menu by remember { mutableStateOf(false) }
        val state = if (media == BrowseMedia.NOVELS) novelState else mangaState
        val add = {
            navigator.push(TsuzukiAddSourcesScreen(media))
            Unit
        }
        val tokens = TsuzukiTheme.tokens
        val snackbar = remember { SnackbarHostState() }

        BoxWithConstraints(
            Modifier.fillMaxSize().tsuzukiBackground(tokens).statusBarsPadding().padding(horizontal = 12.dp),
        ) {
            val narrow = maxWidth < 340.dp
            Column(Modifier.fillMaxSize()) {
                BrowsePageHeader(stringResource(MR.strings.label_sources), onBack = { navigator.pop() }) {
                    IconButton(onClick = { query = if (query == null) "" else null }) {
                        Icon(Icons.Outlined.Search, stringResource(MR.strings.action_search))
                    }
                    if (!narrow) {
                        IconButton(onClick = add) {
                            Icon(Icons.Outlined.Add, androidString(R.string.tsz_browse_add))
                        }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Outlined.MoreVert, stringResource(MR.strings.label_more))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (narrow) {
                                DropdownMenuItem(
                                    text = { Text(androidString(R.string.tsz_browse_add)) },
                                    onClick = {
                                        menu = false
                                        add()
                                    },
                                )
                            }
                            DropdownMenuItem(text = { Text(stringResource(MR.strings.extensionStores)) }, onClick = {
                                menu = false
                                navigator.push(
                                    when (media) {
                                        BrowseMedia.NOVELS -> NovelExtensionReposScreen()
                                        BrowseMedia.MANGA -> ExtensionStoresScreen()
                                        BrowseMedia.ANIME -> AnimeExtensionReposScreen
                                    },
                                )
                            })
                            if (media != BrowseMedia.ANIME) {
                                DropdownMenuItem(
                                    text = { Text(androidString(R.string.tsz_browse_languages)) },
                                    onClick = {
                                        menu = false
                                        navigator.push(SourcesFilterScreen(isNovel = media == BrowseMedia.NOVELS))
                                    },
                                )
                            }
                            DropdownMenuItem(text = { Text(androidString(R.string.tsz_browse_move)) }, onClick = {
                                menu = false
                                navigator.push(BrowseMoveSourcesScreen(media))
                            })
                            if (media == BrowseMedia.NOVELS) {
                                DropdownMenuItem(
                                    text = { Text(androidString(R.string.tsz_browse_custom)) },
                                    onClick = {
                                        menu = false
                                        navigator.push(CustomSourcesScreen())
                                    },
                                )
                            }
                        }
                    }
                }
                TsuzukiSegments(
                    allMedia.map { it.setupLabel() },
                    allMedia.indexOf(media),
                    { media = allMedia[it] },
                    Modifier.fillMaxWidth(),
                )
                val healthAnime = if (media == BrowseMedia.ANIME) rememberAnimeBrowseSources().value else emptyList()
                val healthSources = rememberBrowseCatalogues(media, healthAnime)
                BrowseHealthSummary(healthSources) { navigator.push(TsuzukiSourceHealthScreen(media)) }
                query?.let {
                    OutlinedTextField(
                        it,
                        { query = it },
                        Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(MR.strings.action_search)) },
                        singleLine = true,
                    )
                }
                if (media == BrowseMedia.ANIME) {
                    val repos = rememberAnimeBrowseRepos().value
                    val tab = animeExtensionsTab(repos, query, manageOnly = true)
                    tab.content(PaddingValues(0.dp), snackbar)
                } else {
                    if (state.updates > 0) {
                        val updateAll = if (media == BrowseMedia.NOVELS) {
                            novels::updateAllExtensions
                        } else {
                            manga::updateAllExtensions
                        }
                        TextButton(onClick = updateAll) {
                            Text(androidString(R.string.tsz_browse_update_all, state.updates))
                        }
                    }
                    InstalledBrowseSources(state, query.orEmpty())
                }
            }
        }
    }
}

@Composable
private fun BrowseHealthSummary(sources: List<BrowseCatalogue>, onClick: () -> Unit) {
    val health = rememberSourceHealthRecords()
    val today = LocalDate.now().toEpochDay()
    val down = sources.count { !it.local && health[it.healthKey()]?.status(today) == SourceHealthStatus.DOWN }
    val title = stringResource(MR.strings.tsz_source_health)
    val label = if (down > 0) {
        "$title · $down ${SourceHealthStatus.DOWN.label()}"
    } else {
        title
    }
    BrowseDirectoryRow(label, onClick = onClick, health = SourceHealthStatus.DOWN.takeIf { down > 0 })
}

@Composable
private fun InstalledBrowseSources(state: ExtensionScreenState, query: String) {
    val navigator = LocalNavigator.currentOrThrow
    val rows = remember(state.items, query) {
        val extensions = state.items.values.flatten().map { it.extension }.distinctBy { it.pkgName }
        val installed = extensions.flatMap(::installedBrowseRows)
        val needle = query.trim()
        installed.filter { it.first.contains(needle, ignoreCase = true) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.first })
    }
    FastScrollLazyVerticalGrid(GridCells.Fixed(1), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (rows.isNotEmpty()) {
            item {
                TsuzukiSectionLabel(stringResource(MR.strings.ext_installed))
            }
        }
        items(
            rows,
            key = { (_, id, extension) -> "${extension.pkgName}/$id" },
        ) { (name, id, extension) ->
            BrowseDirectoryRow(
                name,
                onClick = {
                    val screen = if (extension is Extension.JsPlugin && id != null) {
                        SourcePreferencesScreen(id)
                    } else {
                        ExtensionDetailsScreen(extension.pkgName)
                    }
                    navigator.push(screen)
                },
            )
        }
    }
}

private fun installedBrowseRows(extension: Extension): List<Triple<String, Long?, Extension>> {
    return when (extension) {
        is Extension.Installed -> {
            val sources = extension.sources.map {
                Triple<String, Long?, Extension>(it.name, it.id, extension)
            }
            sources.ifEmpty { listOf(Triple(extension.name, null, extension)) }
        }
        is Extension.JsPlugin -> extension.sources.takeIf { extension.isInstalled }.orEmpty().map {
            Triple(it.name, it.id, extension)
        }
        is Extension.Untrusted -> listOf(Triple(extension.name, null, extension))
        else -> emptyList()
    }
}

internal data class BrowseMoveSourcesScreen(private val media: BrowseMedia) : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val snackbar = remember { SnackbarHostState() }
        val tab = when (media) {
            BrowseMedia.NOVELS -> novelMigrateSourceTab()
            BrowseMedia.MANGA -> migrateSourceTab()
            BrowseMedia.ANIME -> animeMigrateSourceTab(rememberAnimeBrowseSources().value)
        }
        Column(Modifier.fillMaxSize().tsuzukiBackground(TsuzukiTheme.tokens).statusBarsPadding()) {
            BrowsePageHeader(androidString(R.string.tsz_browse_move), onBack = { navigator.pop() })
            tab.content(PaddingValues(0.dp), snackbar)
        }
    }
}
