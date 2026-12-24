package eu.kanade.presentation.tsuzuki.browse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.interactor.GetEnabledNovelSources
import eu.kanade.domain.source.interactor.GetEnabledSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.SourceOptionsDialog
import eu.kanade.presentation.browse.SourcePinGroupsDialog
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.anime.rememberAnimeDetailsOpener
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.local.LocalAnimeSource
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SourceHealthStatus
import eu.kanade.tachiyomi.ui.browse.source.SourcesViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.NovelGlobalSearchScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal
import tachiyomi.source.local.isLocalNovel
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import androidx.compose.ui.res.stringResource as androidString

@Composable
internal fun rememberBrowseCatalogues(
    media: BrowseMedia,
    animeSources: List<RegisteredAnimeSource>,
): List<BrowseCatalogue> {
    val manager = remember { Injekt.get<SourceManager>() }
    val bookFlow = remember(media) {
        when (media) {
            BrowseMedia.NOVELS -> Injekt.get<GetEnabledNovelSources>().subscribe()
            BrowseMedia.MANGA -> Injekt.get<GetEnabledSources>().subscribe()
            BrowseMedia.ANIME -> kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }
    val books by bookFlow.collectAsState(emptyList())
    val (_, animePins) = rememberAnimeSourcePins()
    return remember(books, animeSources, animePins, media) {
        if (media == BrowseMedia.ANIME) {
            animeSources.mapNotNull {
                val source = it.source as? AnimeCatalogueSource ?: return@mapNotNull null
                BrowseCatalogue(
                    source.id,
                    source.name,
                    source.id.toString() in animePins,
                    local = source.id == LocalAnimeSource.LOCAL_ANIME_SOURCE_ID,
                    anime = source,
                )
            }
        } else {
            uniqueBrowseSources(books).mapNotNull {
                val source = manager.get(it.id) as? CatalogueSource ?: return@mapNotNull null
                BrowseCatalogue(
                    it.id,
                    it.name,
                    Pin.Actual in it.pin,
                    it.isLocal() || it.isLocalNovel(),
                    book = source,
                    model = it,
                )
            }
        }
    }
}

private data class PreviewAction(val next: Boolean, val retry: Boolean)

@Composable
internal fun BrowseLanding(
    media: BrowseMedia,
    allMedia: List<BrowseMedia>,
    animeSources: List<RegisteredAnimeSource>,
    updates: Int,
    onMedia: (BrowseMedia) -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val tokens = TsuzukiTheme.tokens
    val model = viewModel<BrowsePreviewViewModel>()
    val legacyLast = remember { Injekt.get<SourcePreferences>().lastUsedSource }
    val lastByMedia = remember(media) {
        Injekt.get<PreferenceStore>().getLong("tsuzuki_browse_last_${media.name.lowercase()}", -1L)
    }
    val last by lastByMedia.changes().collectAsState(lastByMedia.get())
    val legacy by legacyLast.changes().collectAsState(legacyLast.get())
    val sources = rememberBrowseCatalogues(media, animeSources)
    val health = rememberSourceHealthRecords()
    val today = LocalDate.now().toEpochDay()
    val remote = sources.filterNot { it.local }
    val requested = last.takeIf { it >= 0 } ?: legacy
    val selected = remote.firstOrNull { it.id == requested } ?: remote.firstOrNull { it.pinned } ?: remote.firstOrNull()
    val chips = remember(sources, requested, selected) { browseChipSources(sources, requested, selected?.id) }
    val downloadedOnlyPreference = remember { Injekt.get<BasePreferences>().downloadedOnly }
    val downloadedOnly by downloadedOnlyPreference.changes().collectAsState(downloadedOnlyPreference.get())
    val openAnime = rememberAnimeDetailsOpener()
    var search by rememberSaveable(media) { mutableStateOf<String?>(null) }
    var latestSource by rememberSaveable(media) { mutableStateOf<Long?>(null) }
    var filters by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf<BrowseCatalogue?>(null) }
    val latest = latestSource == selected?.id && selected?.supportsLatest == true
    val key = selected?.let { PreviewKey(media, it.id, latest) }
    val cache by model.cache.entries.collectAsState()
    val preview = key?.let(cache::get)
    fun openSource(source: BrowseCatalogue, filter: Boolean = false) {
        if (!source.local && downloadedOnlyPreference.get()) return
        lastByMedia.set(source.id)
        if (source.anime != null) {
            openAnimeCatalogue(context, source.id, latest = source.id == latestSource)
        } else {
            navigator.push(
                BrowseSourceScreen(source.id, null, startLatest = source.id == latestSource, openFilters = filter),
            )
        }
    }
    var pageAction by remember(key, downloadedOnly, search != null) { mutableStateOf<PreviewAction?>(null) }
    fun request(next: Boolean, retry: Boolean) {
        if (key == null || downloadedOnlyPreference.get() || preview?.loading == true) return
        pageAction = PreviewAction(next, retry)
    }
    LaunchedEffect(key, pageAction) {
        val action = pageAction ?: return@LaunchedEffect
        if (key != null) {
            model.load(key, selected, action.next, action.retry)
            pageAction = null
        }
    }
    LaunchedEffect(key, downloadedOnly, search != null) {
        if (!downloadedOnly && key != null && search == null) model.load(key, selected, false, false)
    }
    BackHandler(enabled = search != null) { search = null }
    Column(Modifier.fillMaxSize().tsuzukiBackground(tokens).statusBarsPadding().padding(horizontal = 12.dp)) {
        if (search != null) {
            val query = search.orEmpty().trim()
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    search = null
                }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(MR.strings.action_webview_back)) }
                OutlinedTextField(
                    value = search.orEmpty(),
                    onValueChange = { search = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(androidString(R.string.tsz_browse_search_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                )
            }
            if (query.isNotEmpty() && !downloadedOnly) {
                val pinned = remote.count { it.pinned }
                if (pinned > 0) {
                    TextButton(onClick = { navigator.push(browseSearchScreen(media, query, pinnedOnly = true)) }) {
                        Text(tsuzukiMenuLabel(androidString(R.string.tsz_browse_search_pinned, pinned)))
                    }
                }
                if (remote.isNotEmpty()) {
                    TextButton(onClick = { navigator.push(browseSearchScreen(media, query, pinnedOnly = false)) }) {
                        Text(tsuzukiMenuLabel(androidString(R.string.tsz_browse_search_all, remote.size)))
                    }
                }
            }
            CatalogueSourceList(
                sources.filter { it.name.contains(query, ignoreCase = true) },
                onOpen = { openSource(it) },
                onOptions = { options = it },
            )
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TsuzukiSegments(
                    allMedia.map {
                        it.setupLabel()
                    },
                    allMedia.indexOf(media),
                    { onMedia(allMedia[it]) },
                    Modifier.weight(1f),
                )
                IconButton(onClick = {
                    search = ""
                }) { Icon(Icons.Outlined.Search, stringResource(MR.strings.action_search)) }
                IconButton(onClick = { navigator.push(ManageSourcesScreen(media, allMedia)) }) {
                    BadgedBox(badge = { if (updates > 0) Badge { Text(updates.toString()) } }) {
                        Icon(Icons.Outlined.Tune, androidString(R.string.tsz_browse_manage))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SourceChip(androidString(R.string.tsz_browse_all, remote.size), false, onClick = {
                        navigator.push(AllBrowseSourcesScreen(media))
                    })
                    chips.forEach { source ->
                        SourceChip(
                            source.name,
                            selected?.id == source.id,
                            onLongClick = { options = source },
                            status = health[source.healthKey()]?.status(today),
                        ) {
                            if (source.id == selected?.id) openSource(source) else lastByMedia.set(source.id)
                        }
                    }
                }
                Box {
                    IconButton(onClick = { filters = true }, enabled = selected != null) {
                        Icon(Icons.Outlined.FilterList, stringResource(MR.strings.action_filter))
                    }
                    DropdownMenu(expanded = filters, onDismissRequest = { filters = false }) {
                        DropdownMenuItem(text = { Text(stringResource(MR.strings.popular)) }, onClick = {
                            latestSource = null
                            filters = false
                        })
                        if (selected?.supportsLatest ==
                            true
                        ) {
                            DropdownMenuItem(text = { Text(stringResource(MR.strings.latest)) }, onClick = {
                                latestSource = selected.id
                                filters = false
                            })
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_filter)) },
                            enabled = selected != null && !downloadedOnly,
                            onClick = {
                                filters = false
                                selected?.let { openSource(it, filter = true) }
                            },
                        )
                    }
                }
            }
            val selectedHealth = selected?.let { health[it.healthKey()] }
            if (selected != null && selectedHealth?.status(today) == SourceHealthStatus.DOWN) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    SourceUnavailableCard(selected, selectedHealth, !downloadedOnly && preview?.loading != true) {
                        request(next = false, retry = true)
                    }
                    TextButton(onClick = { navigator.push(SourceDownScreen(media, selected.id)) }) {
                        Text(tsuzukiMenuLabel(stringResource(MR.strings.tsz_source_health_history)))
                    }
                }
            } else {
                CataloguePreviewGrid(
                    preview = preview,
                    downloadedOnly = downloadedOnly,
                    onOpen = {
                        if (media == BrowseMedia.ANIME) openAnime(it.id) else navigator.push(MangaScreen(it.id))
                    },
                    onRetry = { request(next = preview?.page != null, retry = true) },
                    onNext = { request(next = true, retry = false) },
                )
            }
        }
    }
    options?.let { SourceActions(it) { options = null } }
}

private fun browseSearchScreen(media: BrowseMedia, query: String, pinnedOnly: Boolean) = when (media) {
    BrowseMedia.NOVELS -> NovelGlobalSearchScreen(query, pinnedOnly = pinnedOnly)
    BrowseMedia.MANGA -> GlobalSearchScreen(query, pinnedOnly = pinnedOnly)
    BrowseMedia.ANIME -> {
        AnimeGlobalSearch.openAnimeFirst(query, pinnedOnly)
        NovelGlobalSearchScreen()
    }
}

@Composable
internal fun CataloguePreviewGrid(
    preview: CataloguePreview?,
    downloadedOnly: Boolean,
    onOpen: (CatalogueItem) -> Unit,
    onRetry: () -> Unit,
    onNext: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    LazyVerticalGrid(
        columns = GridCells.Adaptive(98.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(preview?.page?.items.orEmpty(), key = { it.id }) { entry ->
            Box {
                MangaCover.Book(
                    data = entry.cover.takeUnless { downloadedOnly },
                    generatedTitle = entry.title,
                    contentDescription = entry.title,
                    shape = RoundedCornerShape(8.dp),
                    onClick = { onOpen(entry) },
                )
                if (!downloadedOnly && entry.cover != null) {
                    Text(
                        entry.title,
                        Modifier.align(
                            Alignment.BottomStart,
                        ).fillMaxWidth().background(tokens.background.copy(alpha = .88f)).padding(5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.dotOn,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (entry.favorite) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        stringResource(MR.strings.in_library),
                        Modifier.padding(4.dp),
                        tint = tokens.accent,
                    )
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    downloadedOnly && preview?.page?.items.isNullOrEmpty() -> Text(
                        stringResource(MR.strings.label_downloaded_only),
                    )
                    preview?.loading == true -> CircularProgressIndicator(Modifier.padding(12.dp))
                    !downloadedOnly && preview?.error != null -> TextButton(onClick = onRetry) {
                        Text(stringResource(MR.strings.action_retry))
                    }
                    !downloadedOnly && preview?.page?.nextPage != null -> TextButton(onClick = onNext) {
                        Text(androidString(R.string.tsz_browse_more))
                    }
                    preview?.page?.items?.isEmpty() == true -> Text(stringResource(MR.strings.no_results_found))
                }
            }
        }
    }
}

@Composable
private fun SourceChip(
    label: String,
    selected: Boolean,
    onLongClick: (() -> Unit)? = null,
    status: SourceHealthStatus? = null,
    onClick: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    Box(
        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
            .background(if (selected) tokens.accent else tokens.track)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!selected && (status == SourceHealthStatus.DOWN || status == SourceHealthStatus.SLOW)) {
                HealthMark(status)
            }
            Text(
                tsuzukiMenuLabel(label),
                color = if (selected) tokens.onAccent else tokens.dotOn,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
internal fun SourceActions(source: BrowseCatalogue, onDismiss: () -> Unit) {
    val sourceModel = source.model
    if (sourceModel == null) {
        val (prefs, pins) = rememberAnimeSourcePins()
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(source.name) },
            confirmButton = {
                TextButton(onClick = {
                    val id = source.id.toString()
                    prefs.set(if (source.pinned) pins - id else pins + id)
                    onDismiss()
                }) { Text(stringResource(if (source.pinned) MR.strings.action_unpin else MR.strings.action_pin)) }
            },
        )
        return
    }
    val viewModel = viewModel<SourcesViewModel>()
    var groups by remember(source.id) { mutableStateOf(false) }
    if (groups) {
        SourcePinGroupsDialog(
            source = sourceModel,
            pinGroups = remember(sourceModel) { viewModel.getSourcePinGroups(sourceModel) },
            isPinned = source.pinned,
            onTogglePin = { viewModel.togglePin(sourceModel) },
            onConfirm = {
                viewModel.setSourcePinGroups(sourceModel, it)
                onDismiss()
            },
            onDeleteGroup = viewModel::deleteSourcePinGroup,
            onDismiss = onDismiss,
        )
    } else {
        SourceOptionsDialog(
            source = sourceModel,
            onClickPin = {
                viewModel.togglePin(sourceModel)
                onDismiss()
            },
            onClickPinGroups = { groups = true },
            onClickDisable = {
                viewModel.toggleSource(sourceModel)
                onDismiss()
            },
            onDismiss = onDismiss,
        )
    }
}
