package eu.kanade.tachiyomi.tsuzuki.anime.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import cafe.adriel.voyager.navigator.LocalNavigator
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaBottomActionMenu
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillRow
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.anime.AnimeTrackingSheet
import eu.kanade.presentation.tsuzuki.anime.animeDownloadsToDelete
import eu.kanade.presentation.tsuzuki.anime.displayName
import eu.kanade.presentation.tsuzuki.browse.AnimeGlobalSearch
import eu.kanade.presentation.tsuzuki.browse.openAnimeCatalogue
import eu.kanade.presentation.tsuzuki.details.TsuzukiEditAnimeDialog
import eu.kanade.presentation.tsuzuki.selection.LocalSelectionEpisodes
import eu.kanade.presentation.tsuzuki.selection.TsuzukiUndoSnackbarHost
import eu.kanade.presentation.tsuzuki.settings.tsuzukiDialogColor
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeSort
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodes
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.animeEpisodeNumberOrder
import eu.kanade.tachiyomi.tsuzuki.anime.defaultAnimeShelves
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeVideoChoice
import eu.kanade.tachiyomi.tsuzuki.anime.episodesBeforeLastWatched
import eu.kanade.tachiyomi.tsuzuki.anime.excludedAnimeGroups
import eu.kanade.tachiyomi.tsuzuki.anime.filterAnimeGroups
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTrackProgressJob
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking
import eu.kanade.tachiyomi.tsuzuki.anime.track.upcoming
import eu.kanade.tachiyomi.tsuzuki.anime.withUserEdits
import eu.kanade.tachiyomi.tsuzuki.startActivityOrToast
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.NovelGlobalSearchScreen
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.anime.model.AnimeCategory
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.TwoPanelBox
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.NumberFormat
import androidx.compose.ui.res.stringResource as androidStringResource
import tachiyomi.core.common.i18n.stringResource as contextStringResource

@Composable
internal fun AnimeDetailsScreen(
    entry: RegisteredAnimeSource,
    anime: SAnime,
    library: AnimeLibraryStore,
    resumeUrl: String?,
    onBack: () -> Unit,
    /** Owner 2026-11-28: episodes popped in after details opened; with the stored row they load at once. */
    savedAnime: Anime? = null,
    /** Tapping the source name; its catalogue opens when this is null. */
    onSourceClick: (() -> Unit)? = null,
    launchPlayer: (Episode, Boolean) -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // AP7: title, author and genre taps search them on the Anime pill of global search, as book details do. Only
    // where details sit in the main navigator (AnimeDetailsRoute); the catalogue Activity has none.
    val navigator = LocalNavigator.current
    val searchAnime: ((String) -> Unit)? = navigator?.let { nav ->
        { query ->
            AnimeGlobalSearch.openAnimeFirst(query)
            val hideManga = Injekt.get<BasePreferences>().hideMangaUi.get()
            nav.push(if (hideManga) NovelGlobalSearchScreen(query) else GlobalSearchScreen(query))
        }
    }
    // Seasons and duplicates open in place when these details are in place (AnimeDetailsRoute), else the Activity.
    val openDetails = eu.kanade.presentation.tsuzuki.anime.rememberAnimeDetailsOpener()
    val model = remember(entry, anime.url) { AnimeDetailsScreenModel(entry, anime, library, scope, savedAnime) }
    val migrate = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) scope.launch { model.reloadSaved() }
    }
    val details by model.state.collectAsState()
    val downloads = remember { Injekt.get<AnimeDownloads>() }
    val downloadQueue by downloads.state.collectAsState()
    val downloadStatuses = remember(downloadQueue.entries) {
        downloadQueue.entries.associate { it.episodeId to it.status }
    }
    val saved = details.saved
    val storedNotes by remember(library, saved?.id) {
        saved?.let { library.observeNotes(it.id) } ?: flowOf(null)
    }.collectAsState(null)
    val notes = storedNotes ?: saved?.notes.orEmpty()
    var editingNotes by rememberSaveable { mutableStateOf(false) }
    var editingInfo by rememberSaveable { mutableStateOf(false) }
    var notesSaveError by remember { mutableStateOf(false) }
    var showCover by rememberSaveable { mutableStateOf(false) }
    val excludedGroups = saved?.memo?.excludedAnimeGroups().orEmpty()
    val favorite = saved?.takeIf { it.favorite }
    var removing by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val seasons by remember(saved?.id) {
        saved?.let { library.observeSeasons(it.id) } ?: flowOf(emptyList<Anime>())
    }.collectAsState(emptyList())
    val siblings by remember(saved?.parentId) {
        saved?.parentId?.let(library::observeSeasons) ?: flowOf(emptyList<Anime>())
    }.collectAsState(emptyList())
    val seasonChoices = seasons.ifEmpty { siblings.takeIf { it.size > 1 }.orEmpty() }
    val emptyEpisodes = remember { AnimeEpisodes(emptyList(), null) }
    // Null until the database has answered for this anime, so the "no episodes" line never shows while the episodes
    // are still loading (it flashed for a frame or two when an anime opened).
    val loadedEpisodes by remember(saved?.id) {
        saved?.let { library.observeEpisodes(it.id) } ?: flowOf(null)
    }.collectAsState(null)
    val episodeState = loadedEpisodes ?: emptyEpisodes
    // The source's details; [shown] adds the user's edits (AP7-EDIT) and is only for display.
    val display = details.display
    val shown = remember(display, saved?.memo) { display.withUserEdits(saved?.memo) }
    val coverUrl = rememberAnimeCoverUrl(saved?.id, shown.thumbnail_url)
    val filtered = remember(episodeState, details.episodeDisplay, downloadStatuses) {
        details.episodeDisplay.apply(
            episodeState.items,
            downloadStatuses.filterValues { it == AnimeDownloadStatus.Saved }.keys,
        )
    }
    // Episode actions use number order, regardless of the active display sort.
    val ordered by remember(episodeState.items) {
        lazy(LazyThreadSafetyMode.NONE) { episodeState.items.sortedWith(animeEpisodeNumberOrder) }
    }
    val shelves by remember { library.observeShelves() }.collectAsState(emptyList())
    var shelfSelection by remember { mutableStateOf<Set<Long>?>(null) }
    var duplicate by remember { mutableStateOf<AnimeDuplicateMatch?>(null) }
    var selection by rememberSaveable(anime.url) { mutableStateOf(longArrayOf()) }
    val selected = if (selection.isEmpty()) emptyList() else episodeState.items.filter { it.id in selection }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    var showTracking by remember { mutableStateOf(false) }
    // The book action row's tracker count ("2 trackers", accent) on the Tracking tile.
    val tracking = remember { Injekt.get<AnimeTracking>() }
    val trackingCount by remember(saved?.id) {
        saved?.let { tracking.observe(it.id).map { tracks -> tracks.size } } ?: flowOf(0)
    }.collectAsState(0)
    val aniListAiring by remember(saved?.id) {
        saved?.let { anime -> tracking.airing.observe().map { it[anime.id] } } ?: flowOf(null)
    }.collectAsState(null)
    var showFilter by remember { mutableStateOf(false) }
    var externalUrl by remember(display.url) { mutableStateOf<String?>(null) }
    val hideMissing = remember { Injekt.get<LibraryPreferences>().hideMissingChapters.get() }
    val gaps = remember(episodeState.sourceNumbers, hideMissing) {
        if (hideMissing) emptyList() else animeEpisodeGaps(episodeState.sourceNumbers)
    }
    // Between rows only while the list is in number order with nothing filtered out, as in the book chapter list.
    val rows = remember(filtered, gaps, details.episodeDisplay) {
        val marked = details.episodeDisplay.sort == AnimeEpisodeSort.NUMBER && !details.episodeDisplay.hasFilters
        animeEpisodeRows(filtered, if (marked) gaps else emptyList())
    }
    var showSave by remember { mutableStateOf(false) }
    var showDefaults by rememberSaveable { mutableStateOf(false) }
    var showRelated by rememberSaveable(anime.url) { mutableStateOf(false) }
    val offersRelated = remember(entry) { entry.offersRelatedShows() }
    var optionsFor by remember { mutableStateOf<Episode?>(null) }
    val playExternally = rememberAnimeExternalPlayback(library)

    LaunchedEffect(model) { model.refresh() }
    LaunchedEffect(entry, display.url) {
        externalUrl = withContext(Dispatchers.IO) {
            runCatching {
                val source = entry.source as? AnimeHttpSource
                (source?.getAnimeUrl(display) ?: display.url).toHttpUrlOrNull()?.toString()
            }.getOrNull()
        }
    }

    fun mutate(onError: () -> Unit = { saveError = true }, block: suspend () -> Unit) {
        if (saving) return
        saving = true
        saveError = false
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Could not save anime details" }
                onError()
            } finally {
                saving = false
            }
        }
    }

    // P3.1a, as for books: a show new to the library offers its tracking sheet.
    suspend fun addToShelves(shelfIds: Set<Long>) {
        val added = model.state.value.saved?.favorite != true
        model.setFavorite(true, shelfIds)
        val id = model.state.value.saved?.id ?: return
        if (added && withContext(Dispatchers.IO) { tracking.offersOnAdding(id) }) showTracking = true
    }

    // Books' default category: straight onto the default shelf, or the shelf picker when none is chosen.
    suspend fun addToDefaultShelfOrAsk(id: Long) {
        val (defaultShelves, initial) = withContext(Dispatchers.IO) {
            val preferred = defaultAnimeShelves(library)
            preferred to if (preferred == null) library.shelfIds(id) else emptySet()
        }
        if (defaultShelves == null) shelfSelection = initial else addToShelves(defaultShelves)
    }

    fun play(episode: Episode) {
        launchPlayer(episode, !Injekt.get<BasePreferences>().incognitoMode.get())
    }

    fun enqueue(episodes: List<Episode>) {
        downloads.enqueue(entry.source.id, entry.source.name, shown.title, episodes)
    }

    fun toggleSelection(id: Long, fromLongPress: Boolean = false) {
        selection = toggleAnimeEpisodeSelection(filtered, selection, id, fromLongPress)
    }

    suspend fun syncWatchedProgress(changed: List<Episode>) {
        if (!Injekt.get<BasePreferences>().incognitoMode.get()) {
            changed.filter { it.episodeNumber.isFinite() }
                .maxByOrNull(Episode::episodeNumber)
                ?.let { AnimeTrackProgressJob.enqueue(context, it) }
        }
    }

    suspend fun markSeen(ids: Set<Long>, seen: Boolean) =
        syncWatchedProgress(withContext(Dispatchers.IO) { library.setEpisodesSeen(ids, seen) })

    suspend fun bookmark(ids: Set<Long>, enabled: Boolean) =
        withContext(Dispatchers.IO) { library.setEpisodesBookmarked(ids, enabled) }

    fun markPrevious(episode: Episode) {
        val preceding = ordered.takeWhile { it.id != episode.id }.mapTo(mutableSetOf(), Episode::id)
        mutate {
            markSeen(preceding, true)
            selection = longArrayOf()
        }
    }

    fun editShelves(id: Long) {
        scope.launch { shelfSelection = library.shelfIds(id) }
    }

    // As for a book: removing asks first, then offers to delete what was saved.
    fun removeFromLibrary(id: Long) = mutate {
        model.setFavorite(false, emptySet())
        if (animeDownloadsToDelete(downloads.state.value.entries, setOf(id)).isEmpty()) return@mutate
        scope.launch {
            val result = snackbar.showSnackbar(
                message = context.getString(R.string.tsz_anime_delete_downloads_question),
                actionLabel = context.contextStringResource(MR.strings.action_delete),
                withDismissAction = true,
            )
            if (result == SnackbarResult.ActionPerformed) {
                animeDownloadsToDelete(downloads.state.value.entries, setOf(id)).forEach(downloads::remove)
            }
        }
    }

    var resumed by rememberSaveable(anime.url) { mutableStateOf(false) }
    LaunchedEffect(episodeState.items, resumeUrl) {
        if (resumeUrl == null || resumed) return@LaunchedEffect
        val requested = episodeState.items.firstOrNull { it.url == resumeUrl } ?: return@LaunchedEffect
        resumed = true
        play(requested)
    }
    BackHandler(enabled = selected.isNotEmpty()) { selection = longArrayOf() }
    if (removing && favorite != null) {
        AnimeRemoveDialog(shown.title, onDismiss = { removing = false }) { removeFromLibrary(favorite.id) }
    }
    if (showTracking && saved != null) {
        AnimeTrackingSheet(saved, onDismiss = { showTracking = false })
    }

    Scaffold(
        modifier = Modifier.tsuzukiBackground(tokens),
        containerColor = Color.Transparent,
        topBar = {
            AppBar(
                title = null,
                navigateUp = onBack,
                actions = {
                    // P2.6: the book details' menu order, names and icons.
                    val filtering = details.episodeDisplay.hasFilters || excludedGroups.isNotEmpty()
                    AppBarActions(
                        listOfNotNull(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_filter),
                                icon = Icons.Outlined.FilterList,
                                iconTint = if (filtering) {
                                    MaterialTheme.colorScheme.active
                                } else {
                                    LocalContentColor.current
                                },
                                onClick = { showFilter = true },
                                enabled = saved != null && !saving,
                            ),
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_webview_refresh),
                                onClick = model::refresh,
                                icon = TsuzukiMenuIcons.refresh,
                            ),
                            favorite?.let {
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_edit_categories),
                                    onClick = { editShelves(it.id) },
                                    icon = TsuzukiMenuIcons.categories,
                                )
                            },
                            favorite?.let {
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_migrate),
                                    onClick = { migrate.launch(AnimeMigrationActivity.fromAnime(context, it.id)) },
                                    icon = TsuzukiMenuIcons.migrate,
                                )
                            },
                            AppBar.OverflowAction(
                                title = androidStringResource(R.string.tsz_anime_more_related),
                                onClick = { showRelated = true },
                                icon = TsuzukiMenuIcons.similar,
                            ).takeIf { offersRelated },
                            favorite?.let {
                                // AP7-EDIT: the edits survive source refreshes.
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_edit),
                                    onClick = { editingInfo = true },
                                    icon = TsuzukiMenuIcons.edit,
                                )
                            },
                            externalUrl?.let { url ->
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_share),
                                    onClick = {
                                        context.startActivityOrToast(
                                            url.toUri().toShareIntent(context, type = "text/plain"),
                                        )
                                    },
                                    icon = TsuzukiMenuIcons.share,
                                )
                            },
                            favorite?.let {
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_notes),
                                    onClick = { editingNotes = true },
                                    icon = TsuzukiMenuIcons.notes,
                                )
                            },
                        ),
                    )
                },
                actionModeCounter = selected.size,
                onCancelActionMode = { selection = longArrayOf() },
                actionModeActions = {
                    // AP6: as in the book chapter list, the top bar only selects; the actions are in the bottom bar.
                    AppBarActions(
                        listOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_all),
                                icon = Icons.Outlined.SelectAll,
                                onClick = { selection = filtered.map(Episode::id).toLongArray() },
                            ),
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_inverse),
                                icon = Icons.Outlined.FlipToBack,
                                onClick = {
                                    val chosen = selection.toSet()
                                    selection = filtered.map(Episode::id).filterNot { it in chosen }.toLongArray()
                                },
                            ),
                        ),
                    )
                },
            )
        },
        snackbarHost = { TsuzukiUndoSnackbarHost(snackbar) },
        bottomBar = {
            // AP6: the shared selection bar of the book chapter list.
            val ids = selected.mapTo(mutableSetOf(), Episode::id)
            fun act(block: suspend () -> Unit) = mutate {
                block()
                selection = longArrayOf()
            }
            CompositionLocalProvider(LocalSelectionEpisodes provides true) {
                MangaBottomActionMenu(
                    visible = selected.isNotEmpty() && !saving,
                    modifier = Modifier.fillMaxWidth(),
                    onBookmarkClicked = { act { bookmark(ids, true) } }
                        .takeIf { selected.any { !it.bookmark } },
                    onRemoveBookmarkClicked = { act { bookmark(ids, false) } }
                        .takeIf { selected.isNotEmpty() && selected.all(Episode::bookmark) },
                    onMarkAsReadClicked = { act { markSeen(ids, true) } }
                        .takeIf { selected.any { !it.seen } },
                    onMarkAsUnreadClicked = { act { markSeen(ids, false) } }
                        .takeIf { selected.any { it.seen || it.lastSecondSeen > 0 } },
                    onMarkPreviousAsReadClicked = selected.singleOrNull()?.let { episode -> { markPrevious(episode) } },
                    onDownloadClicked = {
                        val chosen = ordered.filter { it.id in ids }
                        chosen.filter { downloadStatuses[it.id] == AnimeDownloadStatus.Failed }
                            .forEach { downloads.retry(it.id) }
                        enqueue(chosen.filter { downloadStatuses[it.id] == null })
                        selection = longArrayOf()
                    }.takeIf {
                        selected.any {
                            downloadStatuses[it.id] == null || downloadStatuses[it.id] == AnimeDownloadStatus.Failed
                        }
                    },
                    onDeleteClicked = {
                        selected.filter { downloadStatuses[it.id] == AnimeDownloadStatus.Saved }
                            .forEach { downloads.remove(it.id) }
                        selection = longArrayOf()
                    }.takeIf { selected.any { downloadStatuses[it.id] == AnimeDownloadStatus.Saved } },
                )
            }
        },
    ) { padding ->
        PullRefresh(
            refreshing = details.refreshing,
            enabled = selected.isEmpty(),
            onRefresh = model::refresh,
            indicatorPadding = padding,
        ) {
            fun LazyListScope.overview(expanded: Boolean) {
                // AP7: one item laid out like the book header (MangaScreen): info, action row, resume tile, then the
                // description with notes and genres, so the gaps between them are the book's, not the list spacing.
                item(key = "anime-overview") {
                    Column {
                        AnimeDetailsHeader(
                            entry.source,
                            shown,
                            isTabletUi = expanded,
                            onCoverClick = { showCover = true }.takeIf { !coverUrl.isNullOrBlank() },
                            onSearch = searchAnime,
                            onSourceClick = onSourceClick ?: { openAnimeCatalogue(context, entry.source.id) },
                            coverUrl = coverUrl,
                        )
                        if (seasonChoices.isNotEmpty()) {
                            val format = NumberFormat.getNumberInstance().apply { isGroupingUsed = false }
                            TsuzukiPillRow(
                                labels = seasonChoices.map { season ->
                                    season.seasonNumber.takeIf { it.isFinite() && it >= 0 }?.let {
                                        androidStringResource(R.string.tsz_anime_season_short, format.format(it))
                                    } ?: season.title
                                },
                                selected = seasonChoices.indexOfFirst { it.id == saved?.id },
                                onClick = { index ->
                                    val season = seasonChoices[index]
                                    if (season.id != saved?.id) openDetails(season.id)
                                },
                            )
                        }
                        val eligible = episodeState.items.filter { episode ->
                            val status = downloadStatuses[episode.id]
                            status == null || status == AnimeDownloadStatus.Failed
                        }
                        AnimeLibraryActions(
                            trackingCount = trackingCount,
                            nextAiringDays = nextAiringDays(episodeState.items, System.currentTimeMillis()),
                            aniListAiring = aniListAiring.upcoming(System.currentTimeMillis()),
                            favorite = saved?.favorite == true,
                            enabled = !saving && selected.isEmpty(),
                            onFavorite = {
                                if (saved?.favorite == true) {
                                    removing = true
                                } else {
                                    mutate {
                                        val adding = withContext(Dispatchers.IO) {
                                            val id = saved?.id ?: library.cacheSearchResult(entry.source.id, display)
                                            checkNotNull(library.getAnime(id))
                                        }
                                        val existing = library.findDuplicate(adding)
                                        if (existing == null) {
                                            addToDefaultShelfOrAsk(adding.id)
                                        } else {
                                            duplicate = AnimeDuplicateMatch(existing, adding)
                                        }
                                    }
                                }
                            },
                            onTrack = if (saved != null) ({ showTracking = true }) else null,
                            // AP-LIB-F1: Save stays in the row (disabled) until the episodes load, no 3-to-4 jump.
                            onSave = if (animeSaveTile(saved != null, eligible.size) != AnimeSaveTile.Hidden) {
                                { showSave = true }
                            } else {
                                null
                            },
                            saveEnabled = eligible.isNotEmpty(),
                            onExternal = externalUrl?.let { url ->
                                {
                                    context.startActivity(
                                        WebViewActivity.newIntent(context, url, title = shown.title),
                                    )
                                }
                            },
                            onEditShelves = favorite?.let { { editShelves(it.id) } },
                            onCopyLink = externalUrl?.let { url -> { context.copyToClipboard(url, url) } },
                        )
                        episodeState.resume?.let { next ->
                            Box(Modifier.padding(vertical = 8.dp)) {
                                AnimeResumeTile(next, selected.isEmpty()) { play(next) }
                            }
                        } ?: run {
                            // A library entry almost always has a next episode: keep its tile's space while the
                            // episodes load, so the page does not jump when it arrives (owner 2026-11-28).
                            if (loadedEpisodes == null && saved?.favorite == true) {
                                Box(
                                    Modifier.padding(vertical = 8.dp)
                                        .alpha(0f)
                                        .clearAndSetSemantics {},
                                ) {
                                    AnimeResumeTile(Episode(animeId = saved.id, url = "", name = ""), false) {}
                                }
                            }
                        }
                        AnimeDetailsDescription(
                            anime = shown,
                            notes = notes,
                            defaultExpanded = expanded,
                            onEditNotes = { if (saved != null) editingNotes = true },
                            onTagSearch = searchAnime,
                        )
                    }
                }
                if (details.refreshFailed || saveError) {
                    item(key = "anime-detail-error") {
                        AnimeCatalogueStatus(stringResource(MR.strings.unknown_error), model::refresh)
                    }
                }
            }

            fun LazyListScope.episodes() {
                if (episodeState.items.isNotEmpty() || episodeState.groups.isNotEmpty()) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                TsuzukiSectionLabel(
                                    text = stringResource(
                                        MR.strings.tsz_anime_episode_progress,
                                        episodeState.items.count(Episode::seen),
                                        episodeState.items.size,
                                    ),
                                )
                                val missing = gaps.sumOf { it.count }
                                if (missing > 0) {
                                    Text(
                                        tsuzukiMenuLabel(
                                            pluralStringResource(R.plurals.tsz_anime_more_missing, missing, missing),
                                        ),
                                        modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
                                        color = tokens.accent,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            if (episodeState.groups.isNotEmpty()) {
                                TsuzukiPill(
                                    text = androidStringResource(R.string.tsz_anime_exclude_groups),
                                    selected = excludedGroups.isNotEmpty(),
                                    count = excludedGroups.size.takeIf { it > 0 },
                                    role = Role.Button,
                                    onClick = { if (!saving) showFilter = true },
                                )
                            }
                        }
                    }
                }
                if (loadedEpisodes != null && filtered.isEmpty() && seasons.isEmpty() && !details.refreshing &&
                    !details.refreshFailed
                ) {
                    item { AnimeCatalogueStatus(androidStringResource(R.string.tsz_anime_no_episodes)) }
                }
                items(
                    rows,
                    key = { row ->
                        when (row) {
                            is AnimeEpisodeRow.Item -> row.episode.id
                            is AnimeEpisodeRow.Missing -> "missing-${row.gap.after}"
                        }
                    },
                    contentType = { if (it is AnimeEpisodeRow.Item) "anime_episode" else "anime_missing" },
                ) { row ->
                    val episode = when (row) {
                        is AnimeEpisodeRow.Item -> row.episode
                        is AnimeEpisodeRow.Missing -> {
                            AnimeMissingEpisodesRow(row.gap.count)
                            return@items
                        }
                    }
                    val status = downloadStatuses[episode.id]
                    // Rows that arrive after the screen fade in instead of popping (owner 2026-11-28).
                    androidx.compose.foundation.layout.Box(
                        Modifier.animateItem(
                            fadeInSpec = androidx.compose.animation.core.tween(EPISODE_FADE_IN_MS),
                            placementSpec = null,
                            fadeOutSpec = null,
                        ),
                    ) {
                        AnimeEpisodeSwipe(
                            episode = episode,
                            downloadStatus = status,
                            enabled = !saving && selected.isEmpty(),
                            onToggleSeen = { mutate { markSeen(setOf(episode.id), !episode.seen) } },
                            onToggleBookmark = {
                                mutate { bookmark(setOf(episode.id), !episode.bookmark) }
                            },
                            onDownload = {
                                when (status) {
                                    null -> enqueue(listOf(episode))
                                    AnimeDownloadStatus.Failed -> downloads.retry(episode.id)
                                    else -> downloads.remove(episode.id)
                                }
                            },
                        ) {
                            AnimeEpisodeTile(
                                source = entry.source,
                                episode = episode,
                                coverUrl = coverUrl,
                                showNumberOnly = details.episodeDisplay.showNumberOnly,
                                selected = episode.id in selection,
                                selectionMode = selected.isNotEmpty(),
                                enabled = !saving,
                                onClick = { if (selected.isEmpty()) play(episode) else toggleSelection(episode.id) },
                                onSelect = { toggleSelection(episode.id, fromLongPress = true) },
                                onMarkSeen = { mutate { markSeen(setOf(episode.id), it) } },
                                onBookmark = { mutate { bookmark(setOf(episode.id), it) } },
                                onMarkPrevious = { markPrevious(episode) },
                                downloadStatus = downloadStatuses[episode.id],
                                onOptions = { optionsFor = episode },
                                onDownload = { enqueue(listOf(episode)) },
                            )
                        }
                    }
                }
            }

            // AP7: the same tablet switch as book details (MangaScreen's isTabletUi), so both use two panes alike.
            Box(Modifier.fillMaxSize()) {
                if (isTabletUi()) {
                    // The book details split: start pane half the width, at most 450dp (MangaScreen's TwoPanelBox).
                    TwoPanelBox(
                        modifier = Modifier.padding(padding),
                        startContent = {
                            LazyColumn(
                                modifier = Modifier.fillMaxHeight(),
                                // The header brings its own 16dp top gap, as in the book pane.
                                contentPadding = PaddingValues(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                overview(expanded = true)
                            }
                        },
                        endContent = {
                            LazyColumn(
                                modifier = Modifier.fillMaxHeight(),
                                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                episodes()
                            }
                        },
                    )
                } else {
                    // AP-PHONE-F2: the Scaffold padding already ends above the selection bar; 12dp more (as in the
                    // tablet pane) keeps the last row clear of it at full scroll.
                    val layoutDirection = LocalLayoutDirection.current
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = padding.calculateStartPadding(layoutDirection),
                            top = padding.calculateTopPadding(),
                            end = padding.calculateEndPadding(layoutDirection),
                            bottom = padding.calculateBottomPadding() + 12.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        overview(expanded = false)
                        episodes()
                    }
                }
            }
        }
    }
    duplicate?.let { match ->
        AnimeDuplicateDialog(
            existing = match.existing,
            adding = match.adding,
            addingSource = entry.source,
            onDismiss = { duplicate = null },
            onAdd = {
                duplicate = null
                mutate { addToDefaultShelfOrAsk(match.adding.id) }
            },
            onOpen = {
                duplicate = null
                openDetails(match.existing.id)
            },
            onMigrate = {
                migrate.launch(AnimeMigrationActivity.fromAnime(context, match.existing.id, match.adding.id))
            },
        )
    }
    shelfSelection?.let { initial ->
        AnimeShelfPicker(shelves, initial, onDismiss = { shelfSelection = null }) { selectedShelves ->
            shelfSelection = null
            mutate { addToShelves(selectedShelves) }
        }
    }
    coverUrl?.takeIf { showCover && it.isNotBlank() }?.let { url ->
        val animeId = saved?.id?.takeIf { url != shown.thumbnail_url }
        val reset: (() -> Unit)? = animeId?.let { id ->
            {
                showCover = false
                mutate { withContext(Dispatchers.IO) { AnimeCustomCover.clear(context, id) } }
            }
        }
        AnimeCoverDialog(entry.source, shown.title, url, onReset = reset) { showCover = false }
    }
    if (editingNotes && saved != null) {
        AnimeNotesDialog(
            initial = notes,
            saving = saving,
            saveError = notesSaveError,
            onDismiss = {
                notesSaveError = false
                editingNotes = false
            },
        ) { text ->
            notesSaveError = false
            mutate(onError = { notesSaveError = true }) {
                withContext(Dispatchers.IO) { library.setNotes(saved.id, text) }
                editingNotes = false
            }
        }
    }
    if (editingInfo && saved != null) {
        TsuzukiEditAnimeDialog(
            anime = saved,
            onDismissRequest = { editingInfo = false },
            onSave = { edits -> mutate { model.setUserEdits(edits) } },
        )
    }
    if (showSave) {
        AnimeSaveSheet(
            ordered = ordered,
            statuses = downloadStatuses,
            onDismiss = { showSave = false },
            onChoose = {
                selection = filtered.filter {
                    val status = downloadStatuses[it.id]
                    status == null || status == AnimeDownloadStatus.Failed
                }.map(Episode::id).toLongArray()
            },
            onSave = { enqueue(it) },
        )
    }
    optionsFor?.let { episode ->
        val status = downloadStatuses[episode.id]
        AnimeEpisodeOptionsSheet(
            entry = entry,
            episode = episode,
            onDismiss = { optionsFor = null },
            onPlay = { video ->
                val track = !Injekt.get<BasePreferences>().incognitoMode.get()
                AnimePlayback.launchEpisode(context, episode.id, track, selectedVideo = video)
            },
            onPlayExternally = { video -> playExternally(shown.title, episode, video) },
            onDownload = { choice: AnimeVideoChoice ->
                downloads.enqueue(entry.source.id, entry.source.name, shown.title, listOf(episode), choice)
            }.takeIf { status == null || status == AnimeDownloadStatus.Failed },
        )
    }
    if (showRelated) {
        AnimeRelatedSheet(entry, display, library, onDismiss = { showRelated = false }) { show ->
            mutate { openDetails(withContext(Dispatchers.IO) { library.cacheSearchResult(entry.source.id, show) }) }
        }
    }
    if (showDefaults) {
        AnimeEpisodeDefaultsDialog(onDismiss = { showDefaults = false }) { applyToLibrary ->
            mutate {
                model.setDefaultEpisodeDisplay(applyToLibrary)
                context.toast(context.getString(R.string.tsz_anime_more_defaults_updated))
            }
        }
    }
    if (showFilter) {
        AnimeEpisodeFilterSheet(
            display = details.episodeDisplay,
            groups = episodeState.groups,
            excludedGroups = excludedGroups,
            onDismiss = { showFilter = false },
            // Same episodes the store marks: excluded subtitle groups are skipped.
            canMarkUntilLastWatched = saved != null && !saving &&
                episodesBeforeLastWatched(ordered.filterAnimeGroups(excludedGroups)).isNotEmpty(),
            onMarkUntilLastWatched = {
                if (saved != null) {
                    showFilter = false
                    mutate {
                        val changed = withContext(Dispatchers.IO) { library.markUntilLastWatched(saved.id) }
                        syncWatchedProgress(changed)
                    }
                }
            },
            onSetAsDefault = { showDefaults = true },
            onReset = { mutate { model.resetEpisodeDisplay() } },
        ) { displayOptions, groups ->
            // Applies at once and stays open, as the book chapter dialog does.
            mutate { model.setEpisodeDisplay(displayOptions, groups) }
        }
    }
}

private data class AnimeDuplicateMatch(val existing: Anime, val adding: Anime)

/** The book details' remove question (RemoveMangaDialog). */
@Composable
private fun AnimeRemoveDialog(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tsuzukiDialogColor() ?: AlertDialogDefaults.containerColor,
        title = { Text(stringResource(MR.strings.are_you_sure)) },
        text = { Text(stringResource(MR.strings.remove_manga, title)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(stringResource(MR.strings.action_remove)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}

@Composable
internal fun AnimeShelfPicker(
    shelves: List<AnimeCategory>,
    initial: Set<Long>,
    onDismiss: () -> Unit,
    onSave: (Set<Long>) -> Unit,
) {
    var selection by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tsuzukiMenuLabel(stringResource(MR.strings.action_move_category))) },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(shelves, key = { it.id }) { shelf ->
                    val selected = shelf.id in selection
                    Row(
                        modifier = Modifier.fillMaxWidth().toggleable(selected, role = Role.Checkbox) {
                            selection = when {
                                shelf.isSystem -> setOf(0L)
                                selected -> (selection - shelf.id).ifEmpty { setOf(0L) }
                                else -> (selection - 0L) + shelf.id
                            }
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(selected, onCheckedChange = null)
                        Text(tsuzukiMenuLabel(shelf.displayName()))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selection) }) { Text(stringResource(MR.strings.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}

@Composable
internal fun AnimeCover(
    source: AnimeSource?,
    anime: SAnime,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String = "",
    coverUrl: String? = anime.thumbnail_url,
) {
    MangaCover.Book(
        rememberAnimeImage(source, coverUrl),
        modifier = modifier,
        contentDescription = contentDescription,
        onClick = onClick,
        generatedTitle = anime.title,
    )
}

@Composable
internal fun rememberAnimeImage(source: AnimeSource?, url: String?): ImageRequest {
    val context = LocalContext.current
    return remember(context, source, url) {
        val httpSource = source as? AnimeHttpSource
        val urlHost = url?.toHttpUrlOrNull()?.host
        ImageRequest.Builder(context).data(url).apply {
            if (httpSource != null && urlHost != null && urlHost == httpSource.baseUrl.toHttpUrlOrNull()?.host) {
                val headers = NetworkHeaders.Builder().apply {
                    httpSource.headers.forEach { (name, value) -> add(name, value) }
                }.build()
                httpHeaders(headers)
            }
        }.build()
    }
}

/** Days until the earliest episode the source dates in the future (0 = within a day), or null when none is. */
internal fun nextAiringDays(episodes: List<Episode>, now: Long): Int? =
    episodes.asSequence().map { it.dateUpload }.filter { it > now }.minOrNull()
        ?.let { ((it - now) / java.util.concurrent.TimeUnit.DAYS.toMillis(1)).toInt() }

/** Episode rows that arrive after the details screen fade in over this long. */
private const val EPISODE_FADE_IN_MS = 150
