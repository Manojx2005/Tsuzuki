package eu.kanade.presentation.tsuzuki.anime

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.library.components.DownloadsBadge
import eu.kanade.presentation.library.components.LanguageBadge
import eu.kanade.presentation.library.components.LibrarySelectionToolbar
import eu.kanade.presentation.library.components.UnreadBadge
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillRow
import eu.kanade.presentation.theme.tsuzuki.TsuzukiProgressBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTile
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackEnabled
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.library.LibrarySearchOptionsButton
import eu.kanade.presentation.tsuzuki.selection.TsuzukiSelectedCover
import eu.kanade.presentation.tsuzuki.selection.TsuzukiUndoSnackbarHost
import eu.kanade.presentation.tsuzuki.updates.AnimeAiringStrip
import eu.kanade.presentation.tsuzuki.updates.rememberAnimeAiringToday
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryDisplay
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryEntry
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryOptionPreferences
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryOptions
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibrarySort
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.tsuzuki.anime.ContinueAnime
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.animeSeasonGrouping
import eu.kanade.tachiyomi.tsuzuki.anime.applyAnimeLibraryOptions
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import eu.kanade.tachiyomi.tsuzuki.anime.groupAnimeSeasons
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeCatalogueActivity
import eu.kanade.tachiyomi.tsuzuki.anime.ui.rememberAnimeCoverUrl
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.NovelsTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.anime.model.AnimeCategory
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.BadgeGroup
import tachiyomi.presentation.core.components.Pill
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.seconds
import tachiyomi.core.common.i18n.stringResource as contextStringResource

internal const val SAVED_ANIME_ID = "saved_anime_id"
internal const val RESUME_ANIME_EPISODE_ID = "resume_anime_episode_id"

internal fun openAnime(context: Context, animeId: Long, resumeId: Long? = null) {
    if (!TsuzukiAnime.enabled) return
    val intent = Intent(context, AnimeCatalogueActivity::class.java).putExtra(SAVED_ANIME_ID, animeId)
    if (resumeId != null) intent.putExtra(RESUME_ANIME_EPISODE_ID, resumeId)
    context.startActivity(intent)
}

internal data object AnimeLibraryTab : Tab {
    override val options: TabOptions
        @Composable get() = TabOptions(index = 8u, title = stringResource(MR.strings.tsz_anime_media))

    @Composable
    override fun Content() {
        if (!TsuzukiAnime.enabled) return
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val store = remember { Injekt.get<AnimeLibraryStore>() }
        WarmAnimeSources()
        // Null until the database answers, so "your anime library is empty" never flashes (owner 2026-11-28).
        val loadedLibrary by remember { store.observeLibrary() }.collectAsState(null)
        val library = loadedLibrary.orEmpty()
        val shelves by remember { store.observeShelves() }.collectAsState(emptyList())
        val groupSeasons by remember { animeSeasonGrouping(Injekt.get()) }.collectAsState()
        var selectedShelf by rememberSaveable { mutableLongStateOf(0L) }
        var query by rememberSaveable { mutableStateOf<String?>(null) }
        val activeShelf = shelves.indexOfFirst { it.id == selectedShelf }.coerceAtLeast(0)
        val shelfId = shelves.getOrNull(activeShelf)?.id ?: 0L
        val search = query.orEmpty().trim()
        // AY-INT item 5: More › Downloaded only also narrows the anime library to downloaded anime.
        val downloadedOnly by remember { Injekt.get<BasePreferences>().downloadedOnly }.collectAsState()
        val downloads by remember { Injekt.get<AnimeDownloads>().state }.collectAsState()
        val savedAnime = remember(downloads) { downloads.savedAnimeIds() }
        // AP8: Filter / Sort / Display options, in the book library's sheet.
        val optionPrefs = remember { AnimeLibraryOptionPreferences(Injekt.get()) }
        val trackers = rememberSignedInAnimeTrackers()
        val tracked by optionPrefs.tracked.collectAsState()
        val options = AnimeLibraryOptions(
            sort = optionPrefs.sort.collectAsState().value,
            descending = optionPrefs.descending.collectAsState().value,
            downloaded = optionPrefs.downloaded.collectAsState().value,
            unwatched = optionPrefs.unwatched.collectAsState().value,
            started = optionPrefs.started.collectAsState().value,
            completed = optionPrefs.completed.collectAsState().value,
            // Books' rule: one filter per tracker once more than one is signed in, so a hidden one never applies.
            tracked = if (trackers.size > 1) TriState.DISABLED else tracked,
            display = optionPrefs.display.collectAsState().value,
            bookmarked = optionPrefs.bookmarked.collectAsState().value,
            trackers = if (trackers.size > 1) {
                trackers.associate { tracker ->
                    tracker.id to remember(tracker.id) { optionPrefs.tracker(tracker.id) }.collectAsState().value
                }
            } else {
                emptyMap()
            },
            randomSeed = optionPrefs.randomSeed.collectAsState().value,
        )
        var showOptions by rememberSaveable { mutableStateOf(false) }
        val extras = rememberAnimeLibraryExtras(store, trackers, airing = options.sort == AnimeLibrarySort.NEXT_AIRING)
        val libraryPrefs = remember { Injekt.get<LibraryPreferences>() }
        val badges = rememberAnimeLibraryBadges(downloads)
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val columnCount by (if (landscape) libraryPrefs.landscapeColumns else libraryPrefs.portraitColumns)
            .collectAsState()
        val matchesSearch = rememberAnimeSearch(search, libraryPrefs)
        val filtered =
            remember(library, shelfId, matchesSearch, groupSeasons, downloadedOnly, savedAnime, options, extras) {
                val matches = library.filter {
                    shelfId in it.shelfIds && (!downloadedOnly || it.anime.id in savedAnime) &&
                        (matchesSearch == null || matchesSearch(it.anime))
                }
                val trackedIds = extras.trackerIds.keys
                val order = applyAnimeLibraryOptions(matches.map { it.anime }, options, savedAnime, trackedIds, extras)
                    .withIndex().associate { (index, anime) -> anime.id to index }
                val sorted = matches.filter { it.anime.id in order }.sortedBy { order.getValue(it.anime.id) }
                if (groupSeasons && search.isEmpty()) groupAnimeSeasons(sorted) else sorted
            }
        val selection = remember { AnimeLibrarySelection() }
        val actions = remember { AnimeLibraryActions() }
        val actionModel = viewModel<AnimeLibraryActionModel>()
        val haptic = LocalHapticFeedback.current
        val visibleIds = remember(filtered) { filtered.map { it.anime.id } }
        val selected = library.map(AnimeLibraryEntry::anime).filter { it.id in selection.ids }
        val selecting = selected.isNotEmpty()
        BackHandler(enabled = tsuzukiBackEnabled(selecting, HomeScreen), onBack = selection::clear)
        LaunchedEffect(selecting) { HomeScreen.showBottomNav(!selecting) }
        AnimeLibraryActionDialogs(actions)
        if (showOptions) {
            AnimeLibraryOptionsSheet(
                preferences = optionPrefs,
                onDismiss = { showOptions = false },
                onEditShelves = {
                    showOptions = false
                    navigator.push(AnimeShelvesScreen())
                },
            )
        }
        val scope = rememberCoroutineScope()
        var pulled by remember { mutableStateOf(false) }
        val startUpdate: (Long?) -> Unit = { shelf ->
            scope.launch {
                val message = if (AnimeLibraryUpdateJob.isActive(context)) {
                    MR.strings.update_already_running
                } else {
                    AnimeLibraryUpdateJob.start(context, shelf)
                    if (shelf == null) MR.strings.updating_library else MR.strings.updating_category
                }
                actionModel.snackbar.showSnackbar(context.contextStringResource(message))
            }
        }
        // The book library's tab settings. With the tabs hidden the title names the shelf and the overflow switches it.
        val categoryTabs by libraryPrefs.categoryTabs.collectAsState()
        val showCount by libraryPrefs.categoryNumberOfItems.collectAsState()
        val hiddenShelves = !categoryTabs && shelves.size > 1
        var choosingShelf by remember { mutableStateOf(false) }
        val showShelf: (Long) -> Unit = {
            selection.clear()
            selectedShelf = it
        }
        if (choosingShelf) {
            AnimeShelfMenu(shelves, shelfId, onSelect = showShelf, onDismiss = { choosingShelf = false })
        }
        val tokens = TsuzukiTheme.tokens
        val compact = LocalConfiguration.current.screenWidthDp < 600
        val bottomPad = when {
            selecting -> 12.dp
            compact -> 108.dp
            else -> 24.dp
        }
        Scaffold(
            modifier = Modifier.tsuzukiBackground(tokens),
            containerColor = Color.Transparent,
            topBar = topBar@{
                if (selecting) {
                    LibrarySelectionToolbar(
                        selectedCount = selected.size,
                        onClickUnselectAll = selection::clear,
                        onClickSelectAll = { selection.selectAll(visibleIds) },
                        onClickInvertSelection = { selection.invert(visibleIds) },
                    )
                    return@topBar
                }
                SearchToolbar(
                    searchQuery = query,
                    onChangeSearchQuery = { query = it },
                    titleContent = {
                        val shelf = shelves.getOrNull(activeShelf)?.takeIf { hiddenShelves }
                        AnimeLibraryTitle(
                            title = shelf?.displayName() ?: stringResource(MR.strings.label_library),
                            count = when {
                                !showCount -> null
                                shelf != null -> library.count { shelf.id in it.shelfIds }
                                else -> library.size
                            },
                        )
                    },
                    actions = {
                        IconButton(onClick = { showOptions = true }) {
                            Icon(
                                Icons.Outlined.FilterList,
                                stringResource(MR.strings.action_filter),
                                tint = if (options.hasFilters) tokens.accent else LocalContentColor.current,
                            )
                        }
                        if (query != null) {
                            LibrarySearchOptionsButton(anime = true)
                            return@SearchToolbar
                        }
                        // AP8: the book library toolbar's overflow: update, open a random title.
                        AppBarActions(
                            listOfNotNull(
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.tsz_anime_shelves),
                                    onClick = { choosingShelf = true },
                                    icon = TsuzukiMenuIcons.categories,
                                ).takeIf { hiddenShelves },
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_update_library),
                                    onClick = { startUpdate(null) },
                                    icon = TsuzukiMenuIcons.update,
                                ),
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_update_category),
                                    onClick = { startUpdate(shelfId) },
                                    icon = TsuzukiMenuIcons.update,
                                ),
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_open_random_manga),
                                    icon = TsuzukiMenuIcons.random,
                                    onClick = {
                                        val random = filtered.randomOrNull()
                                        if (random != null) {
                                            openAnimeInPlace(random.anime, navigator::push)
                                        } else {
                                            scope.launch {
                                                actionModel.snackbar.showSnackbar(
                                                    context.contextStringResource(
                                                        MR.strings.information_no_entries_found,
                                                    ),
                                                )
                                            }
                                        }
                                    },
                                ),
                            ),
                        )
                    },
                )
            },
            bottomBar = {
                if (selecting) {
                    AnimeLibraryActionBar(selected, actions, actionModel, actionModel.snackbar, selection::clear)
                }
            },
            snackbarHost = { TsuzukiUndoSnackbarHost(actionModel.snackbar) },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                AnimeLibraryMedia(onMediaChange = selection::clear)
                if (shelves.size > 1 && (categoryTabs || search.isNotEmpty())) {
                    TsuzukiPillRow(
                        labels = shelves.map { shelf ->
                            "${shelf.displayName()} ${library.count { shelf.id in it.shelfIds }}"
                        },
                        selected = activeShelf,
                        onClick = { showShelf(shelves[it].id) },
                    )
                }
                if (filtered.isEmpty() && loadedLibrary != null) {
                    val message = if (library.isEmpty()) {
                        MR.strings.tsz_anime_library_empty
                    } else {
                        MR.strings.no_results_found
                    }
                    Text(
                        tsuzukiMenuLabel(stringResource(message)),
                        color = tokens.mutedText,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                PullRefresh(
                    refreshing = pulled,
                    enabled = !selecting,
                    onRefresh = {
                        startUpdate(shelfId)
                        scope.launch {
                            // As in the book library: the update goes on in the background, so only acknowledge it.
                            pulled = true
                            delay(1.seconds)
                            pulled = false
                        }
                    },
                ) {
                    LazyVerticalGrid(
                        // The whole page can be pulled, also when the shelf is short or empty.
                        modifier = Modifier.fillMaxSize(),
                        columns = when {
                            options.display == AnimeLibraryDisplay.LIST -> GridCells.Fixed(1)
                            columnCount > 0 -> GridCells.Fixed(columnCount)
                            compact -> GridCells.Fixed(3)
                            else -> GridCells.Adaptive(126.dp)
                        },
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(filtered, key = { it.anime.id }) { item ->
                            val id = item.anime.id
                            val onLongClick = {
                                selection.range(id, visibleIds)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            val onOpen = {
                                if (selecting) selection.toggle(id) else openAnimeInPlace(item.anime, navigator::push)
                            }
                            val itemBadges = badges.forAnime(item.anime)
                            val onContinue = rememberContinueWatching(item.anime, selecting)
                            if (options.display == AnimeLibraryDisplay.LIST) {
                                AnimeLibraryListRow(
                                    item.anime,
                                    id in selection.ids,
                                    selecting,
                                    itemBadges,
                                    onContinue,
                                    onLongClick,
                                    onOpen,
                                )
                            } else {
                                AnimeLibraryCover(
                                    item.anime,
                                    selected = id in selection.ids,
                                    selectionMode = selecting,
                                    onLongClick = onLongClick,
                                    badges = itemBadges,
                                    display = options.display,
                                    onContinue = onContinue,
                                    onOpen = onOpen,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeLibraryMedia(onMediaChange: () -> Unit) {
    val tabNavigator = LocalTabNavigator.current
    val preferences = remember { Injekt.get<LibraryPreferences>() }
    val joined by preferences.joinedLibrary.collectAsState()
    val hideManga by remember { Injekt.get<BasePreferences>().hideMangaUi }.collectAsState()
    val labels = buildList {
        if (joined) add(stringResource(MR.strings.tsz_library_all))
        if (!joined || !hideManga) add(stringResource(TDMR.strings.label_novels))
        if (!hideManga) add(stringResource(TDMR.strings.label_manga))
        add(stringResource(MR.strings.tsz_anime_media))
    }
    val slideFrom = remember { eu.kanade.presentation.tsuzuki.library.LibraryMediaSlide.take() }
    TsuzukiSegments(labels, selected = labels.lastIndex, slideFrom = slideFrom, onClick = { selected ->
        if (selected != labels.lastIndex) {
            eu.kanade.presentation.tsuzuki.library.LibraryMediaSlide.leave(labels.lastIndex)
            onMediaChange()
            if (joined) {
                val filter = when (selected) {
                    0 -> TriState.DISABLED
                    1 -> TriState.ENABLED_IS
                    else -> TriState.ENABLED_NOT
                }
                preferences.filterNovel().set(filter)
            }
            tabNavigator.current = if (joined || selected == 0) NovelsTab else LibraryTab
        }
    })
}

@Composable
internal fun TsuzukiAnimeWatch(bottomPad: Dp, onBrowse: () -> Unit) {
    if (!TsuzukiAnime.enabled) return
    val context = LocalContext.current
    val navigator = LocalNavigator.currentOrThrow
    val tabNavigator = LocalTabNavigator.current
    val store = remember { Injekt.get<AnimeLibraryStore>() }
    WarmAnimeSources()
    val next by remember { store.observeWatchHero() }.collectAsState(null)
    val loadedLibrary by remember { store.observeLibrary() }.collectAsState(null)
    val library = loadedLibrary.orEmpty()
    val airing = rememberAnimeAiringToday(store)
    val tokens = TsuzukiTheme.tokens
    BoxWithConstraints {
        // Tablets (600 dp and wider) put the preview beside the title so the rest of Watch stays above the fold.
        val wide = maxWidth >= 600.dp
        val side = if (wide) 28.dp else 16.dp
        LazyColumn(
            contentPadding = PaddingValues(start = side, end = side, bottom = bottomPad),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The resume card loads after the library. The list stays at this item, so the card is not left above it.
            item(key = "top") { Spacer(Modifier.fillMaxWidth()) }
            next?.let { resume ->
                item(key = "continue_watching") {
                    AnimeWatchHero(resume, wide) { openAnime(context, resume.anime.id, resume.episode.id) }
                }
            }
            airing?.let { entry -> item(key = "airing_today") { AnimeAiringStrip(entry) } }
            if (library.isNotEmpty()) item(key = "watch_activity") { WatchActivityTiles(store) }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tsuzukiMenuLabel(stringResource(MR.strings.label_library)),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.dotOn,
                    )
                    TextButton(onClick = { tabNavigator.current = AnimeLibraryTab }) {
                        Text(tsuzukiMenuLabel(stringResource(MR.strings.tsz_anime_media)))
                    }
                }
            }
            if (loadedLibrary != null && library.isEmpty()) {
                item {
                    TsuzukiTile(Modifier.fillMaxWidth(), padding = 16.dp) {
                        Text(
                            tsuzukiMenuLabel(stringResource(MR.strings.tsz_anime_library_empty)),
                            color = tokens.mutedText,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = onBrowse) { Text(tsuzukiMenuLabel(stringResource(MR.strings.browse))) }
                    }
                }
            } else {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(library, key = { it.anime.id }) { item ->
                            AnimeLibraryCover(item.anime, Modifier.width(108.dp)) {
                                openAnimeInPlace(item.anime, navigator::push)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeWatchHero(resume: ContinueAnime, wide: Boolean, onOpen: () -> Unit) {
    val tokens = TsuzukiTheme.tokens
    val foreground = if (tokens.isDot) tokens.dotOn else tokens.onAccent
    val muted = if (tokens.isDot) tokens.mutedText else foreground.copy(alpha = 0.75f)
    val thumbnail = @Composable { modifier: Modifier ->
        eu.kanade.tachiyomi.tsuzuki.anime.preview.AnimeEpisodeThumbnail(
            sourceId = resume.anime.source,
            episode = resume.episode,
            coverUrl = rememberAnimeCoverUrl(resume.anime.id, resume.anime.thumbnailUrl),
            modifier = modifier.aspectRatio(16f / 9f),
            hero = true,
        )
    }
    val details = @Composable { modifier: Modifier ->
        Row(
            modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    tsuzukiMenuLabel(
                        stringResource(
                            if (resume.fromHistory) {
                                MR.strings.tsz_anime_continue_watching
                            } else {
                                MR.strings.tsz_anime_start_watching
                            },
                        ),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                )
                Text(
                    tsuzukiMenuLabel(resume.anime.title),
                    style = MaterialTheme.typography.displaySmall,
                    color = foreground,
                    maxLines = if (wide) 3 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    tsuzukiMenuLabel(resume.episode.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                    maxLines = if (wide) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(
                    if (tokens.isDot) tokens.accent else tokens.onAccent,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = if (tokens.isDot) tokens.onAccent else tokens.accent,
                )
            }
        }
    }
    TsuzukiTile(
        modifier = Modifier.fillMaxWidth().tsuzukiClickable(role = Role.Button, onClick = onOpen),
        padding = 0.dp,
    ) {
        val background = Modifier.fillMaxWidth().background(if (tokens.isDot) Color.Transparent else tokens.accent)
        if (wide) {
            Row(
                background.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                thumbnail(Modifier.weight(0.55f))
                details(Modifier.weight(0.45f))
            }
        } else {
            Column(background.padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                thumbnail(Modifier.fillMaxWidth())
                details(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun AnimeLibraryCover(
    anime: Anime,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    badges: AnimeCoverBadges = AnimeCoverBadges(),
    display: AnimeLibraryDisplay = AnimeLibraryDisplay.GRID,
    coverShape: Shape = MaterialTheme.shapes.extraSmall,
    onContinue: (() -> Unit)? = null,
    onOpen: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    Column(
        modifier
            .alpha(if (selectionMode && !selected) 0.55f else 1f)
            .then(if (selectionMode) Modifier.semantics { this.selected = selected } else Modifier)
            .tsuzukiClickable(role = Role.Button, onClick = onOpen, onLongClick = onLongClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth()) {
            MangaCover.Book(
                rememberAnimeCoverUrl(anime.id, anime.thumbnailUrl),
                modifier = Modifier.fillMaxWidth(),
                shape = coverShape,
                generatedTitle = anime.title,
            )
            // AP8: the book covers' badges, following Library settings' download / unread badge switches.
            if (badges.unwatched > 0 || badges.downloaded > 0) {
                BadgeGroup(Modifier.padding(4.dp).align(Alignment.TopStart)) {
                    DownloadsBadge(badges.downloaded)
                    UnreadBadge(badges.unwatched)
                }
            }
            if (badges.isLocal || badges.language.isNotEmpty()) {
                BadgeGroup(Modifier.padding(4.dp).align(Alignment.TopEnd)) {
                    LanguageBadge(isLocal = badges.isLocal, sourceLanguage = badges.language)
                }
            }
            if (display == AnimeLibraryDisplay.COMPACT) {
                // AP8: compact grid, the title over the cover's lower edge as in the book library.
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f)),
                    ),
                )
                Text(
                    tsuzukiMenuLabel(anime.title),
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                        .padding(end = if (onContinue != null) 36.dp else 0.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onContinue != null) {
                AnimeContinueButton(onContinue, Modifier.align(Alignment.BottomEnd).padding(6.dp))
            }
            if (selected) TsuzukiSelectedCover()
        }
        if (display != AnimeLibraryDisplay.GRID) return@Column
        Text(
            tsuzukiMenuLabel(anime.title),
            style = MaterialTheme.typography.titleSmall,
            color = tokens.dotOn,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (anime.totalCount > 0) {
            Text(
                tsuzukiMenuLabel(
                    stringResource(MR.strings.tsz_anime_episode_progress, anime.seenCount, anime.totalCount),
                ),
                color = tokens.mutedText,
                style = MaterialTheme.typography.labelSmall,
            )
            TsuzukiProgressBar(anime.seenCount.toFloat() / anime.totalCount, dots = 12, thickness = 4.dp)
        }
    }
}

/** AP8: the library's List display, a book-library list row: cover, title, episode progress. */
@Composable
internal fun AnimeLibraryListRow(
    anime: Anime,
    selected: Boolean,
    selectionMode: Boolean,
    badges: AnimeCoverBadges,
    onContinue: (() -> Unit)?,
    onLongClick: () -> Unit,
    onOpen: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    Row(
        Modifier.fillMaxWidth()
            .alpha(if (selectionMode && !selected) 0.55f else 1f)
            .then(if (selectionMode) Modifier.semantics { this.selected = selected } else Modifier)
            .tsuzukiClickable(role = Role.Button, onClick = onOpen, onLongClick = onLongClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(48.dp)) {
            MangaCover.Book(
                rememberAnimeCoverUrl(anime.id, anime.thumbnailUrl),
                modifier = Modifier.fillMaxWidth(),
                generatedTitle = anime.title,
            )
            if (selected) TsuzukiSelectedCover()
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                tsuzukiMenuLabel(anime.title),
                style = MaterialTheme.typography.titleSmall,
                color = tokens.dotOn,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (anime.totalCount > 0) {
                Text(
                    tsuzukiMenuLabel(
                        stringResource(MR.strings.tsz_anime_episode_progress, anime.seenCount, anime.totalCount),
                    ),
                    color = tokens.mutedText,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        BadgeGroup {
            DownloadsBadge(badges.downloaded)
            UnreadBadge(badges.unwatched)
            LanguageBadge(isLocal = badges.isLocal, sourceLanguage = badges.language)
        }
        if (onContinue != null) AnimeContinueButton(onContinue)
    }
}

/** The book library toolbar's title: with "Show number of items", the count follows it. */
@Composable
private fun AnimeLibraryTitle(title: String, count: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppBarTitle(title, Modifier.weight(1f, false))
        if (count != null) {
            Pill(
                text = "$count",
                color = TsuzukiTheme.tokens.dotOn.copy(alpha = 0.12f),
                contentColor = TsuzukiTheme.tokens.dotOn,
                fontSize = 14.sp,
            )
        }
    }
}

/** Switches shelf while "Show category tabs" is off. */
@Composable
private fun AnimeShelfMenu(
    shelves: List<AnimeCategory>,
    selected: Long,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(MR.strings.tsz_anime_shelves)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                shelves.forEach { shelf ->
                    RadioItem(label = shelf.displayName(), selected = shelf.id == selected) {
                        onSelect(shelf.id)
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}

@Composable
internal fun AnimeCategory.displayName(): String =
    if (isSystem) stringResource(MR.strings.label_default) else name

/**
 * PLAYER-WARM (Aniyomi comparison, 2026-11-28): Aniyomi's extensions are loaded long before its player opens; here
 * they were loaded by the first screen that asked, so Continue watching straight from Watch or the anime Library
 * paid for loading every installed extension before the episode could even be requested. Load them in the
 * background while these screens are up (a no-op once loaded; idle work only, after the first frame).
 */
@Composable
private fun WarmAnimeSources() {
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(ANIME_SOURCES_WARM_DELAY_MS)
        try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                Injekt.get<eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager>().ensureLoaded()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog.w("could not warm the anime sources", e)
        }
    }
}

/** Long enough for the screen's first frames to draw before extension loading competes for the CPU. */
private const val ANIME_SOURCES_WARM_DELAY_MS = 600L
