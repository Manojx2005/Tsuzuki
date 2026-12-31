package eu.kanade.presentation.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.FilterChip
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.history.components.HistoryItem
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.tsuzuki.history.TsuzukiAnimeHistory
import eu.kanade.presentation.tsuzuki.history.TsuzukiHistorySelection
import eu.kanade.presentation.tsuzuki.history.rememberAnimeHistory
import eu.kanade.presentation.tsuzuki.history.showAnimeHistory
import eu.kanade.presentation.tsuzuki.selection.SelectionAction
import eu.kanade.presentation.tsuzuki.selection.TsuzukiSelectionBar
import eu.kanade.presentation.tsuzuki.selection.TsuzukiUndoSnackbarHost
import eu.kanade.presentation.tsuzuki.settings.isTsuzukiStyle
import eu.kanade.presentation.util.rememberTimestampFormatter
import eu.kanade.tachiyomi.ui.history.HistoryFilter
import eu.kanade.tachiyomi.ui.history.HistoryViewModel
import kotlinx.datetime.LocalDate
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun HistoryScreen(
    state: HistoryViewModel.State,
    snackbarHostState: SnackbarHostState,
    showFilterChips: Boolean = true,
    onSearchQueryChange: (String?) -> Unit,
    onClickCover: (mangaId: Long) -> Unit,
    onClickResume: (mangaId: Long, chapterId: Long) -> Unit,
    onClickFavorite: (mangaId: Long) -> Unit,
    onDialogChange: (HistoryViewModel.Dialog?) -> Unit,
    onFilterSelected: (HistoryFilter) -> Unit,
    onGroupByNovelChanged: (Boolean) -> Unit,
    onLoadNextPage: () -> Unit,
    showAllFilter: Boolean = true,
    showMangaFilter: Boolean = true,
    onRemoveSelected: ((List<HistoryWithRelations>) -> Unit)? = null,
) {
    val tsuzuki = isTsuzukiStyle()
    val animeHistory = if (tsuzuki) rememberAnimeHistory() else emptyList()
    val hasAnimeHistory = showAnimeHistory(animeHistory.isNotEmpty())
    var animeSelected by rememberSaveable { mutableStateOf(false) }
    val showingAnime = hasAnimeHistory && animeSelected
    // Each pill keeps its scroll position.
    val lists = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val selection = remember { TsuzukiHistorySelection() }
    val rows = remember(state.list) { state.list.orEmpty().filterIsInstance<HistoryUiModel.Item>().map { it.item } }
    val selected = remember(rows, selection.ids) { rows.filter { it.id in selection.ids } }
    val selecting = selected.isNotEmpty() && !showingAnime
    BackHandler(enabled = selecting, onBack = selection::clear)
    LaunchedEffect(state.searchQuery, state.filter, state.groupByNovel) { selection.clear() }

    fun selectBookFilter(filter: HistoryFilter) {
        animeSelected = false
        onFilterSelected(filter)
    }

    Scaffold(
        topBar = { scrollBehavior ->
            if (selecting) {
                AppBar(
                    title = null,
                    actionModeCounter = selected.size,
                    onCancelActionMode = selection::clear,
                    actionModeActions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_select_all),
                                    icon = Icons.Outlined.SelectAll,
                                    onClick = { selection.selectAll(rows) },
                                ),
                            ),
                        )
                    },
                    scrollBehavior = scrollBehavior,
                )
                return@Scaffold
            }
            SearchToolbar(
                titleContent = { AppBarTitle(stringResource(MR.strings.history)) },
                searchQuery = state.searchQuery,
                onChangeSearchQuery = onSearchQueryChange,
                actions = historyActions@{
                    if (showingAnime) {
                        eu.kanade.presentation.tsuzuki.history.TsuzukiAnimeHistoryActions(state.groupByNovel, onGroupByNovelChanged)
                        return@historyActions
                    }
                    AppBarActions(
                        listOf(
                            AppBar.Action(
                                title = stringResource(
                                    if (state.groupByNovel) MR.strings.tsz_action_list_view else MR.strings.tsz_action_last_only,
                                ),
                                icon = if (state.groupByNovel) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                                onClick = { onGroupByNovelChanged(!state.groupByNovel) },
                            ),
                            AppBar.Action(
                                title = stringResource(MR.strings.pref_clear_history),
                                icon = Icons.Outlined.DeleteSweep,
                                onClick = {
                                    onDialogChange(HistoryViewModel.Dialog.DeleteAll)
                                },
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            if (selecting && onRemoveSelected != null) {
                TsuzukiSelectionBar(
                    listOf(
                        SelectionAction(stringResource(MR.strings.action_remove), Icons.Outlined.Delete, {
                            selection.clear()
                            onRemoveSelected(selected)
                        }),
                    ),
                )
            }
        },
        snackbarHost = {
            if (tsuzuki) TsuzukiUndoSnackbarHost(snackbarHostState) else SnackbarHost(snackbarHostState)
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier.padding(contentPadding),
        ) {
            if (showFilterChips || hasAnimeHistory) {
                val filterScroll = if (hasAnimeHistory) Modifier.horizontalScroll(rememberScrollState()) else Modifier
                // A pill's weighted label needs finite width inside the scrollable row.
                val pillModifier = if (hasAnimeHistory) Modifier.width(IntrinsicSize.Max) else Modifier
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(filterScroll)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens.style !=
                        eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
                    ) {
                        // Tsuzuki themes: pills (board "History").
                        if (showAllFilter) {
                            eu.kanade.presentation.theme.tsuzuki.TsuzukiPill(
                                modifier = pillModifier,
                                text = stringResource(MR.strings.all),
                                selected = !showingAnime && state.filter == HistoryFilter.ALL,
                                onClick = { selectBookFilter(HistoryFilter.ALL) },
                            )
                        }
                        if (showMangaFilter) {
                            eu.kanade.presentation.theme.tsuzuki.TsuzukiPill(
                                modifier = pillModifier,
                                text = stringResource(TDMR.strings.label_manga),
                                selected = !showingAnime && state.filter == HistoryFilter.MANGA,
                                onClick = { selectBookFilter(HistoryFilter.MANGA) },
                            )
                        }
                        eu.kanade.presentation.theme.tsuzuki.TsuzukiPill(
                            modifier = pillModifier,
                            text = stringResource(TDMR.strings.label_novels),
                            selected = !showingAnime && state.filter == HistoryFilter.NOVELS,
                            onClick = { selectBookFilter(HistoryFilter.NOVELS) },
                        )
                        if (hasAnimeHistory) {
                            TsuzukiPill(
                                modifier = pillModifier,
                                text = stringResource(MR.strings.tsz_anime_media),
                                selected = showingAnime,
                                onClick = {
                                    selection.clear()
                                    animeSelected = true
                                },
                            )
                        }
                    } else {
                        if (showAllFilter) {
                            FilterChip(
                                selected = state.filter == HistoryFilter.ALL,
                                onClick = { onFilterSelected(HistoryFilter.ALL) },
                                label = { Text(stringResource(MR.strings.all)) },
                            )
                        }
                        if (showMangaFilter) {
                            FilterChip(
                                selected = state.filter == HistoryFilter.MANGA,
                                onClick = { onFilterSelected(HistoryFilter.MANGA) },
                                label = { Text(stringResource(TDMR.strings.label_manga)) },
                            )
                        }
                        FilterChip(
                            selected = state.filter == HistoryFilter.NOVELS,
                            onClick = { onFilterSelected(HistoryFilter.NOVELS) },
                            label = { Text(stringResource(TDMR.strings.label_novels)) },
                        )
                    }
                }
            }

            if (showingAnime) {
                lists.SaveableStateProvider("anime") {
                    TsuzukiAnimeHistory(animeHistory, state.searchQuery, state.groupByNovel)
                }
                return@Scaffold
            }
            val history = state.list?.let { books ->
                if (hasAnimeHistory && state.filter == HistoryFilter.ALL) {
                    eu.kanade.presentation.tsuzuki.history.mergeAnimeIntoHistory(
                        books = books,
                        anime = animeHistory,
                        searchQuery = state.searchQuery,
                        allBooksLoaded = rows.size < state.limit,
                        timeZone = kotlinx.datetime.TimeZone.currentSystemDefault(),
                    )
                } else {
                    books
                }
            }
            when {
                history == null -> {
                    LoadingScreen()
                }
                history.isEmpty() -> {
                    val msg = if (!state.searchQuery.isNullOrEmpty()) {
                        MR.strings.no_results_found
                    } else {
                        MR.strings.information_no_recent_manga
                    }
                    EmptyScreen(
                        stringRes = msg,
                    )
                }
                else -> lists.SaveableStateProvider(state.filter.name) {
                    HistoryScreenContent(
                        history = history,
                        onClickCover = { history -> onClickCover(history.mangaId) },
                        onClickResume = { history -> onClickResume(history.mangaId, history.chapterId) },
                        onClickDelete = { item -> onDialogChange(HistoryViewModel.Dialog.Delete(item)) },
                        onClickFavorite = { history -> onClickFavorite(history.mangaId) },
                        onLoadNextPage = onLoadNextPage,
                        selected = selection.ids,
                        onLongPress = if (tsuzuki && onRemoveSelected != null) {
                            { row -> selection.extendTo(row.id, rows) }
                        } else {
                            null
                        },
                        onToggle = if (selecting) selection::toggle else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryScreenContent(
    history: List<HistoryUiModel>,
    onClickCover: (HistoryWithRelations) -> Unit,
    onClickResume: (HistoryWithRelations) -> Unit,
    onClickDelete: (HistoryWithRelations) -> Unit,
    onClickFavorite: (HistoryWithRelations) -> Unit,
    onLoadNextPage: () -> Unit,
    selected: Set<Long>,
    onLongPress: ((HistoryWithRelations) -> Unit)?,
    onToggle: ((Long) -> Unit)?,
) {
    val timeFormatter = rememberTimestampFormatter()
    val tsuzukiStats = eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens.style !=
        eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
    FastScrollLazyColumn {
        if (tsuzukiStats) {
            item(key = "tsuzuki-history-stats") {
                eu.kanade.presentation.tsuzuki.history.TsuzukiHistoryStatsTiles()
            }
        }
        items(
            items = history,
            key = {
                when (it) {
                    is HistoryUiModel.Header -> "history-date-${it.date}"
                    is HistoryUiModel.Item -> "history-item-${it.item.id}"
                    is HistoryUiModel.Anime -> "history-anime-${it.item.episodeId}"
                }
            },
            contentType = {
                when (it) {
                    is HistoryUiModel.Header -> "header"
                    is HistoryUiModel.Item -> "item"
                    is HistoryUiModel.Anime -> "anime"
                }
            },
        ) { item ->
            when (item) {
                is HistoryUiModel.Header -> {
                    if (eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens.style !=
                        eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
                    ) {
                        eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel(
                            modifier = Modifier.animateItem(),
                            text = relativeDateText(item.date),
                        )
                    } else {
                        ListGroupHeader(
                            modifier = Modifier.animateItem(),
                            text = relativeDateText(item.date),
                        )
                    }
                }
                is HistoryUiModel.Item -> {
                    val value = item.item
                    HistoryItem(
                        modifier = Modifier.animateItem(),
                        history = value,
                        timeFormatter = timeFormatter,
                        onClickCover = { if (onToggle != null) onToggle(value.id) else onClickCover(value) },
                        onClickResume = { if (onToggle != null) onToggle(value.id) else onClickResume(value) },
                        onClickDelete = { onClickDelete(value) },
                        onClickFavorite = { onClickFavorite(value) },
                        selected = value.id in selected,
                        selectionMode = onToggle != null,
                        onLongClick = onLongPress?.let { press -> { press(value) } },
                    )
                }
                is HistoryUiModel.Anime -> eu.kanade.presentation.tsuzuki.history.TsuzukiAnimeHistoryEntry(
                    item = item.item,
                    timeFormatter = timeFormatter,
                    modifier = Modifier.animateItem(),
                )
            }
        }
        item(key = "history-load-more") {
            LaunchedEffect(Unit) {
                onLoadNextPage()
            }
        }
    }
}

sealed interface HistoryUiModel {
    data class Header(val date: LocalDate) : HistoryUiModel
    data class Item(val item: HistoryWithRelations) : HistoryUiModel

    /** Tsuzuki (AY-INT): a watched episode shown in History › All. */
    data class Anime(val item: tachiyomi.domain.history.anime.model.AnimeHistoryDisplay) : HistoryUiModel
}

@PreviewLightDark
@Composable
internal fun HistoryScreenPreviews(
    @PreviewParameter(HistoryviewModelStateProvider::class)
    historyState: HistoryViewModel.State,
) {
    TachiyomiPreviewTheme {
        HistoryScreen(
            state = historyState,
            snackbarHostState = SnackbarHostState(),
            onSearchQueryChange = {},
            onClickCover = {},
            onClickResume = { _, _ -> run {} },
            onDialogChange = {},
            onClickFavorite = {},
            onFilterSelected = {},
            onGroupByNovelChanged = {},
            onLoadNextPage = {},
            showMangaFilter = true,
        )
    }
}
