package eu.kanade.tachiyomi.tsuzuki.anime.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillRow
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.tsuzuki.anime.animeDownloadsToDelete
import eu.kanade.presentation.tsuzuki.browse.AnimeGlobalSearch
import eu.kanade.presentation.tsuzuki.browse.openAnimeCatalogue
import eu.kanade.presentation.tsuzuki.components.errorHeading
import eu.kanade.presentation.tsuzuki.selection.TsuzukiUndoSnackbarHost
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeSort
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodes
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.animeEpisodeNumberOrder
import eu.kanade.tachiyomi.tsuzuki.anime.defaultAnimeShelves
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import eu.kanade.tachiyomi.tsuzuki.anime.excludedAnimeGroups
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTrackProgressJob
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking
import eu.kanade.tachiyomi.tsuzuki.anime.track.upcoming
import eu.kanade.tachiyomi.tsuzuki.anime.withUserEdits
import eu.kanade.tachiyomi.tsuzuki.error.ErrorCopy
import eu.kanade.tachiyomi.tsuzuki.error.errorCopyForUi
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.NovelGlobalSearchScreen
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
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
    val editingNotesState = rememberSaveable { mutableStateOf(false) }
    var editingNotes by editingNotesState
    val editingInfoState = rememberSaveable { mutableStateOf(false) }
    var editingInfo by editingInfoState
    val notesSaveErrorState = remember { mutableStateOf<ErrorCopy?>(null) }
    val coverState = rememberSaveable { mutableStateOf(false) }
    var showCover by coverState
    val excludedGroups = saved?.memo?.excludedAnimeGroups().orEmpty()
    val favorite = saved?.takeIf { it.favorite }
    val removingState = rememberSaveable { mutableStateOf(false) }
    var removing by removingState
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
    val shelfSelectionState = rememberSaveable(anime.url) { mutableStateOf<LongArray?>(null) }
    var shelfSelection by shelfSelectionState
    var duplicateIds by rememberSaveable(anime.url) { mutableStateOf<LongArray?>(null) }
    val duplicate by produceState<AnimeDuplicateMatch?>(null, library, duplicateIds) {
        value = null
        val ids = duplicateIds ?: return@produceState
        value = withContext(Dispatchers.IO) {
            val existing = library.getAnime(ids[0])
            val adding = library.getAnime(ids[1])
            if (existing != null && adding != null) AnimeDuplicateMatch(existing, adding) else null
        }
    }
    val selectionState = rememberSaveable(anime.url) { mutableStateOf(longArrayOf()) }
    val selected = if (selectionState.value.isEmpty()) {
        emptyList()
    } else {
        episodeState.items.filter {
            it.id in
                selectionState.value
        }
    }
    val savingState = remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<ErrorCopy?>(null) }
    val trackingState = rememberSaveable(anime.url) { mutableStateOf(false) }
    var showTracking by trackingState
    // The book action row's tracker count ("2 trackers", accent) on the Tracking tile.
    val tracking = remember { Injekt.get<AnimeTracking>() }
    val trackingCount by remember(saved?.id) {
        saved?.let { tracking.observe(it.id).map { tracks -> tracks.size } } ?: flowOf(0)
    }.collectAsState(0)
    val aniListAiring by remember(saved?.id) {
        saved?.let { anime -> tracking.airing.observe().map { it[anime.id] } } ?: flowOf(null)
    }.collectAsState(null)
    val showFilterState = rememberSaveable(anime.url) { mutableStateOf(false) }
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
    val saveState = rememberSaveable(anime.url) { mutableStateOf(false) }
    var showSave by saveState
    val defaultsState = rememberSaveable { mutableStateOf(false) }
    val relatedState = rememberSaveable(anime.url) { mutableStateOf(false) }
    var showRelated by relatedState
    val offersRelated = remember(entry) { entry.offersRelatedShows() }
    val optionsForState = rememberSaveable(anime.url) { mutableStateOf<Long?>(null) }
    val ui = remember(selectionState, savingState, showFilterState, optionsForState) {
        AnimeDetailsUiState(selectionState, savingState, showFilterState, optionsForState)
    }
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

    fun mutate(onError: (ErrorCopy) -> Unit = { saveError = it }, block: suspend () -> Unit) {
        if (ui.saving) return
        ui.saving = true
        saveError = null
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AnimeLog.w("Could not save anime details", e)
                onError(errorCopyForUi(e))
            } finally {
                ui.saving = false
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
        if (defaultShelves == null) shelfSelection = initial.toLongArray() else addToShelves(defaultShelves)
    }

    fun play(episode: Episode) {
        launchPlayer(episode, !Injekt.get<BasePreferences>().incognitoMode.get())
    }

    fun enqueue(episodes: List<Episode>) {
        downloads.enqueue(entry.source.id, entry.source.name, shown.title, episodes)
    }

    fun toggleSelection(id: Long, fromLongPress: Boolean = false) {
        ui.selection = toggleAnimeEpisodeSelection(filtered, ui.selection, id, fromLongPress)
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
            ui.selection = longArrayOf()
        }
    }

    fun editShelves(id: Long) {
        scope.launch { shelfSelection = library.shelfIds(id).toLongArray() }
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
    BackHandler(enabled = selected.isNotEmpty()) { ui.selection = longArrayOf() }
    AnimeDetailsRemoveAndTrackingDialogs(
        shown.title,
        saved,
        favorite,
        removingState,
        trackingState,
        ::removeFromLibrary,
    )

    Scaffold(
        modifier = Modifier.tsuzukiBackground(tokens),
        containerColor = Color.Transparent,
        topBar = {
            AnimeDetailsTopBar(
                onBack = onBack,
                filtering = details.episodeDisplay.hasFilters || excludedGroups.isNotEmpty(),
                canFilter = saved != null && !ui.saving,
                onFilter = { ui.showFilter = true },
                onRefresh = model::refresh,
                onEditShelves = favorite?.let { { editShelves(it.id) } },
                onMigrate = favorite?.let { { migrate.launch(AnimeMigrationActivity.fromAnime(context, it.id)) } },
                onRelated = { showRelated = true }.takeIf { offersRelated },
                onEdit = favorite?.let { { editingInfo = true } },
                shareUrl = externalUrl,
                onNotes = favorite?.let { { editingNotes = true } },
                selectedCount = selected.size,
                onCancelSelection = { ui.selection = longArrayOf() },
                onSelectAll = { ui.selection = filtered.map(Episode::id).toLongArray() },
                onSelectInverse = {
                    val chosen = ui.selection.toSet()
                    ui.selection = filtered.map(Episode::id).filterNot { it in chosen }.toLongArray()
                },
            )
        },
        snackbarHost = { TsuzukiUndoSnackbarHost(snackbar) },
        bottomBar = {
            AnimeDetailsSelectionBar(
                ui = ui,
                selected = selected,
                ordered = { ordered },
                downloadStatuses = downloadStatuses,
                downloads = downloads,
                mutate = { mutate(block = it) },
                bookmark = ::bookmark,
                markSeen = ::markSeen,
                markPrevious = ::markPrevious,
                enqueue = ::enqueue,
            )
        },
    ) { padding ->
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
                        enabled = !ui.saving && selected.isEmpty(),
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
                                        duplicateIds = longArrayOf(existing.id, adding.id)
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
            (details.refreshError ?: saveError)?.let { error ->
                item(key = "anime-detail-error") {
                    AnimeCatalogueStatus(context.errorHeading(error), model::refresh)
                }
            }
        }

        AnimeDetailsEpisodeList(
            padding = padding,
            details = details,
            ui = ui,
            episodeState = episodeState,
            episodesLoaded = loadedEpisodes != null,
            filtered = filtered,
            seasons = seasons,
            gaps = gaps,
            rows = rows,
            excludedGroups = excludedGroups,
            downloadStatuses = downloadStatuses,
            selected = selected,
            entry = entry,
            coverUrl = coverUrl,
            downloads = downloads,
            onRefresh = model::refresh,
            mutate = { mutate(block = it) },
            markSeen = ::markSeen,
            bookmark = ::bookmark,
            play = ::play,
            markPrevious = ::markPrevious,
            toggleSelection = ::toggleSelection,
            enqueue = ::enqueue,
            overview = { expanded -> overview(expanded) },
        )
    }
    AnimeDetailsLibraryDialogs(
        context = context,
        entry = entry,
        shown = shown,
        saved = saved,
        coverUrl = coverUrl,
        notes = notes,
        shelves = shelves,
        ui = ui,
        duplicate = duplicate?.takeIf {
            duplicateIds?.let { ids -> ids[0] == it.existing.id && ids[1] == it.adding.id } ==
                true
        },
        dismissDuplicate = { duplicateIds = null },
        shelfSelectionState = shelfSelectionState,
        coverState = coverState,
        editingNotesState = editingNotesState,
        notesSaveErrorState = notesSaveErrorState,
        editingInfoState = editingInfoState,
        library = library,
        model = model,
        mutate = { mutate(block = it) },
        mutateNotes = ::mutate,
        addToDefaultShelfOrAsk = ::addToDefaultShelfOrAsk,
        addToShelves = ::addToShelves,
        openDetails = openDetails,
        migrate = { existing, adding ->
            migrate.launch(AnimeMigrationActivity.fromAnime(context, existing, adding))
        },
    )
    AnimeDetailsEpisodeSheets(
        context = context,
        ui = ui,
        entry = entry,
        display = display,
        shown = shown,
        saved = saved,
        details = details,
        episodeState = episodeState,
        excludedGroups = excludedGroups,
        filtered = filtered,
        ordered = { ordered },
        downloadStatuses = downloadStatuses,
        downloads = downloads,
        saveState = saveState,
        relatedState = relatedState,
        defaultsState = defaultsState,
        library = library,
        model = model,
        enqueue = ::enqueue,
        playExternally = playExternally,
        openDetails = openDetails,
        mutate = { mutate(block = it) },
        syncWatchedProgress = ::syncWatchedProgress,
    )
}
