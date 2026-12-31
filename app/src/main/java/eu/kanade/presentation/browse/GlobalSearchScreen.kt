package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import eu.kanade.presentation.browse.components.GlobalSearchCardRow
import eu.kanade.presentation.browse.components.GlobalSearchErrorResultItem
import eu.kanade.presentation.browse.components.GlobalSearchLoadingResultItem
import eu.kanade.presentation.browse.components.GlobalSearchResultItem
import eu.kanade.presentation.browse.components.GlobalSearchToolbar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.tsuzuki.browse.AnimeGlobalSearchResults
import eu.kanade.presentation.tsuzuki.browse.AnimeSearchFilterPills
import eu.kanade.presentation.tsuzuki.browse.NoPinnedSourcesText
import eu.kanade.presentation.tsuzuki.browse.SearchMediaPills
import eu.kanade.presentation.tsuzuki.browse.TsuzukiGlobalSearchSummary
import eu.kanade.presentation.tsuzuki.browse.animeSearchRows
import eu.kanade.presentation.tsuzuki.browse.rememberAnimeGlobalSearch
import eu.kanade.presentation.tsuzuki.browse.rememberAnimeSearchActions
import eu.kanade.presentation.tsuzuki.browse.searchElapsed
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.nameWithTypeTag
import eu.kanade.tachiyomi.tsuzuki.search.BookSearchKind
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchItemResult
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.manga.model.Manga
import tachiyomi.presentation.core.components.material.Scaffold

@Composable
fun GlobalSearchScreen(
    state: SearchViewModel.State,
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onChangeSearchFilter: (SourceFilter) -> Unit,
    onToggleResults: () -> Unit,
    getManga: @Composable (Manga) -> State<Manga>,
    onClickSource: (Source) -> Unit,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    allowAnimeSearch: Boolean = false,
    onChangeKind: (BookSearchKind) -> Unit = {},
    onRetrySource: ((Source) -> Unit)? = null,
) {
    val animeSearch = rememberAnimeGlobalSearch(allowAnimeSearch, state)
    val selectedAnimeSearch = animeSearch?.takeIf { it.selected }
    // Novels, manga and anime in one list.
    val together = animeSearch?.takeIf { !it.selected && state.kind == BookSearchKind.ALL }
    val togetherActions = together?.let { rememberAnimeSearchActions(it) }
    Scaffold(
        topBar = { scrollBehavior ->
            GlobalSearchToolbar(
                searchQuery = state.searchQuery,
                progress = if (selectedAnimeSearch != null) 0 else state.progress + (together?.finished ?: 0),
                total = state.total + (together?.results?.size ?: 0),
                navigateUp = navigateUp,
                onChangeSearchQuery = onChangeSearchQuery,
                onSearch = selectedAnimeSearch?.let { it::submit } ?: onSearch,
                hideSourceFilter = false,
                sourceFilter = state.sourceFilter,
                pinGroups = state.pinGroups,
                onChangeSearchFilter = onChangeSearchFilter,
                onlyShowHasResults = state.onlyShowHasResults,
                onToggleResults = onToggleResults,
                scrollBehavior = scrollBehavior,
                mediaSelector = if (allowAnimeSearch && TsuzukiTheme.tokens.style != TsuzukiStyle.NONE) {
                    { SearchMediaPills(animeSearch, state, onChangeKind) }
                } else {
                    null
                },
                sourceFilters = selectedAnimeSearch?.let { { AnimeSearchFilterPills(it) } },
            )
        },
    ) { paddingValues ->
        if (selectedAnimeSearch != null) {
            AnimeGlobalSearchResults(selectedAnimeSearch, paddingValues)
            return@Scaffold
        }
        GlobalSearchContent(
            items = state.filteredItems,
            operationKey = state.searchQuery,
            contentPadding = paddingValues,
            getManga = getManga,
            onClickSource = onClickSource,
            onClickItem = onClickItem,
            onLongClickItem = onLongClickItem,
            onRetrySource = onRetrySource,
            header = if (TsuzukiTheme.tokens.style != TsuzukiStyle.NONE) {
                {
                    val searchedNowhere = state.total == 0 && together?.results.isNullOrEmpty()
                    if (searchedNowhere && state.submittedQuery != null &&
                        state.sourceFilter == SourceFilter.PinnedOnly
                    ) {
                        NoPinnedSourcesText()
                    }
                    TsuzukiGlobalSearchSummary(
                        state.resultCount + (together?.resultCount ?: 0),
                        searchElapsed(state.elapsedMillis, together),
                    )
                }
            } else {
                null
            },
            afterMatches = togetherActions?.let { { animeSearchRows(it, state.onlyShowHasResults) } },
        )
    }
}

@Composable
internal fun GlobalSearchContent(
    items: Map<Source, SearchItemResult>,
    contentPadding: PaddingValues,
    getManga: @Composable (Manga) -> State<Manga>,
    onClickSource: (Source) -> Unit,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    fromSourceId: Long? = null,
    header: (@Composable () -> Unit)? = null,
    operationKey: Any? = null,
    onRetrySource: ((Source) -> Unit)? = null,
    afterMatches: (LazyListScope.() -> Unit)? = null,
) {
    // Sources with results come first; the anime sources follow them, before those without.
    val matches = if (afterMatches == null) {
        0
    } else {
        items.values.count { it is SearchItemResult.Success && !it.isEmpty }
    }
    LazyColumn(
        contentPadding = contentPadding,
    ) {
        header?.let { item(key = "tsz-summary") { it() } }
        if (matches == 0) afterMatches?.invoke(this)
        items.entries.forEachIndexed { index, (source, result) ->
            if (index > 0 && index == matches) afterMatches?.invoke(this)
            item(key = source.id) {
                val name = source.nameWithTypeTag()
                GlobalSearchResultItem(
                    title = fromSourceId?.let { "▶ $name".takeIf { source.id == fromSourceId } } ?: name,
                    subtitle = LocaleHelper.getLocalizedDisplayName(source.lang),
                    onClick = { onClickSource(source) },
                    modifier = Modifier.animateItem(),
                ) {
                    when (result) {
                        SearchItemResult.Loading -> {
                            if (eu.kanade.presentation.tsuzuki.settings.isTsuzukiStyle()) {
                                eu.kanade.presentation.tsuzuki.components.TsuzukiLoadingStages(
                                    what = source.name,
                                    steps = listOf(
                                        tachiyomi.presentation.core.i18n.stringResource(
                                            tachiyomi.i18n.MR.strings.tsz_error_fetch,
                                        ),
                                    ),
                                    currentStep = 0,
                                    operationKey = operationKey to source.id,
                                    onRetry = onRetrySource?.let { retry -> { retry(source) } },
                                )
                            } else {
                                GlobalSearchLoadingResultItem()
                            }
                        }
                        is SearchItemResult.Success -> {
                            GlobalSearchCardRow(
                                titles = result.result,
                                getManga = getManga,
                                onClick = onClickItem,
                                onLongClick = onLongClickItem,
                            )
                        }
                        is SearchItemResult.Error -> {
                            if (eu.kanade.presentation.tsuzuki.settings.isTsuzukiStyle()) {
                                eu.kanade.presentation.tsuzuki.components.TsuzukiErrorState(
                                    error = result.throwable,
                                    whatFailed = source.name,
                                    onRetry = onRetrySource?.let { retry -> { retry(source) } },
                                    onExtensions = eu.kanade.presentation.tsuzuki.components.extensionsAction(),
                                )
                            } else {
                                GlobalSearchErrorResultItem(message = result.throwable.message)
                            }
                        }
                    }
                }
            }
        }
        if (matches > 0 && matches == items.size) afterMatches?.invoke(this)
    }
}
