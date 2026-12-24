package eu.kanade.presentation.library.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.SearchToolbar
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.Pill
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active

@Composable
fun LibraryToolbar(
    hasActiveFilters: Boolean,
    selectedCount: Int,
    title: LibraryToolbarTitle,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
    onClickFilter: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomManga: () -> Unit,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onSearchClear: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior?,
    onClickMassImport: (() -> Unit)? = null,
    onClickImportEpub: (() -> Unit)? = null,
    onClickFindDuplicates: (() -> Unit)? = null,
    onClickQueries: (() -> Unit)? = null,
    onClickCategoryActions: (() -> Unit)? = null,
    onClickUpdateCategory: (() -> Unit)? = null,
    /** Tsuzuki themes: shown under the bar (Novels / Manga switch, board "LibraryList"). */
    below: (@Composable () -> Unit)? = null,
) {
    if (below == null) {
        LibraryToolbarBar(
            hasActiveFilters = hasActiveFilters,
            selectedCount = selectedCount,
            title = title,
            onClickUnselectAll = onClickUnselectAll,
            onClickSelectAll = onClickSelectAll,
            onClickInvertSelection = onClickInvertSelection,
            onClickFilter = onClickFilter,
            onClickRefresh = onClickRefresh,
            onClickGlobalUpdate = onClickGlobalUpdate,
            onClickOpenRandomManga = onClickOpenRandomManga,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            onSearch = onSearch,
            onSearchClear = onSearchClear,
            scrollBehavior = scrollBehavior,
            onClickMassImport = onClickMassImport,
            onClickImportEpub = onClickImportEpub,
            onClickFindDuplicates = onClickFindDuplicates,
            onClickQueries = onClickQueries,
            onClickCategoryActions = onClickCategoryActions,
            onClickUpdateCategory = onClickUpdateCategory,
        )
    } else {
        androidx.compose.foundation.layout.Column {
            LibraryToolbarBar(
                hasActiveFilters = hasActiveFilters,
                selectedCount = selectedCount,
                title = title,
                onClickUnselectAll = onClickUnselectAll,
                onClickSelectAll = onClickSelectAll,
                onClickInvertSelection = onClickInvertSelection,
                onClickFilter = onClickFilter,
                onClickRefresh = onClickRefresh,
                onClickGlobalUpdate = onClickGlobalUpdate,
                onClickOpenRandomManga = onClickOpenRandomManga,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                onSearch = onSearch,
                onSearchClear = onSearchClear,
                scrollBehavior = scrollBehavior,
                onClickMassImport = onClickMassImport,
                onClickImportEpub = onClickImportEpub,
                onClickFindDuplicates = onClickFindDuplicates,
                onClickQueries = onClickQueries,
                onClickCategoryActions = onClickCategoryActions,
                onClickUpdateCategory = onClickUpdateCategory,
            )
            below()
        }
    }
}

@Composable
private fun LibraryToolbarBar(
    hasActiveFilters: Boolean,
    selectedCount: Int,
    title: LibraryToolbarTitle,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
    onClickFilter: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomManga: () -> Unit,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onSearchClear: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior?,
    onClickMassImport: (() -> Unit)? = null,
    onClickImportEpub: (() -> Unit)? = null,
    onClickFindDuplicates: (() -> Unit)? = null,
    onClickQueries: (() -> Unit)? = null,
    onClickCategoryActions: (() -> Unit)? = null,
    onClickUpdateCategory: (() -> Unit)? = null,
) = when {
    selectedCount > 0 -> LibrarySelectionToolbar(
        selectedCount = selectedCount,
        onClickUnselectAll = onClickUnselectAll,
        onClickSelectAll = onClickSelectAll,
        onClickInvertSelection = onClickInvertSelection,
    )
    else -> LibraryRegularToolbar(
        title = title,
        hasFilters = hasActiveFilters,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        onSearch = onSearch,
        onSearchClear = onSearchClear,
        onClickFilter = onClickFilter,
        onClickRefresh = onClickRefresh,
        onClickGlobalUpdate = onClickGlobalUpdate,
        onClickOpenRandomManga = onClickOpenRandomManga,
        scrollBehavior = scrollBehavior,
        onClickMassImport = onClickMassImport,
        onClickImportEpub = onClickImportEpub,
        onClickFindDuplicates = onClickFindDuplicates,
        onClickQueries = onClickQueries,
        onClickCategoryActions = onClickCategoryActions,
        onClickUpdateCategory = onClickUpdateCategory,
    )
}

@Composable
private fun LibraryRegularToolbar(
    title: LibraryToolbarTitle,
    hasFilters: Boolean,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onSearchClear: () -> Unit,
    onClickFilter: () -> Unit,
    onClickRefresh: () -> Unit,
    onClickGlobalUpdate: () -> Unit,
    onClickOpenRandomManga: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior?,
    onClickMassImport: (() -> Unit)? = null,
    onClickImportEpub: (() -> Unit)? = null,
    onClickFindDuplicates: (() -> Unit)? = null,
    onClickQueries: (() -> Unit)? = null,
    onClickCategoryActions: (() -> Unit)? = null,
    onClickUpdateCategory: (() -> Unit)? = null,
) {
    val pillAlpha = if (isSystemInDarkTheme()) 0.12f else 0.08f
    SearchToolbar(
        titleContent = title@{
            if (title.categories != null) {
                eu.kanade.presentation.tsuzuki.library.TsuzukiLibraryTitle(
                    title.text,
                    title.numberOfManga,
                    title.categories,
                )
                return@title
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Shared title: picks up the Tsuzuki display face (and stays stock in other themes).
                eu.kanade.presentation.components.AppBarTitle(
                    title = title.text,
                    modifier = Modifier.weight(1f, false),
                )
                if (title.numberOfManga != null) {
                    Pill(
                        text = "${title.numberOfManga}",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = pillAlpha),
                        fontSize = 14.sp,
                    )
                }
            }
        },
        searchQuery = searchQuery,
        onChangeSearchQuery = onSearchQueryChange,
        onSearch = onSearch,
        onClickCloseSearch = onSearchClear,
        actions = {
            val filterTint = if (hasFilters) MaterialTheme.colorScheme.active else LocalContentColor.current
            val actions = mutableListOf(
                AppBar.Action(
                    title = stringResource(MR.strings.action_filter),
                    icon = Icons.Outlined.FilterList,
                    iconTint = filterTint,
                    onClick = onClickFilter,
                ),
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_update_library),
                    onClick = onClickGlobalUpdate, // still triggers full update (sources)
                    icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.update,
                ),
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.tsz_action_reload_library),
                    onClick = onClickRefresh, // now triggers local DB reload
                    icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.reload,
                ),
                AppBar.OverflowAction(
                    title = stringResource(MR.strings.action_open_random_manga),
                    onClick = onClickOpenRandomManga,
                    icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.random,
                ),
            )

            if (onClickUpdateCategory != null) {
                // P2.6: after Update library, as in the anime Library. Pulling the list down does the same.
                actions.add(
                    2,
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_update_category),
                        onClick = onClickUpdateCategory,
                        icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.update,
                    ),
                )
            }

            if (onClickMassImport != null) {
                actions.add(
                    AppBar.OverflowAction(
                        title = stringResource(TDMR.strings.action_mass_import),
                        onClick = onClickMassImport,
                        icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.massImport,
                        dividerBefore = true,
                    ),
                )
            }

            if (onClickImportEpub != null) {
                actions.add(
                    AppBar.OverflowAction(
                        title = stringResource(TDMR.strings.epub_import_title),
                        onClick = onClickImportEpub,
                        icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.importEpub,
                        dividerBefore = onClickMassImport == null,
                    ),
                )
            }

            if (onClickFindDuplicates != null) {
                actions.add(
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.duplicate_find_duplicates),
                        onClick = onClickFindDuplicates,
                        icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.duplicates,
                        dividerBefore = onClickMassImport == null && onClickImportEpub == null,
                    ),
                )
            }

            if (onClickQueries != null) {
                actions.add(
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.tsz_query_title),
                        onClick = onClickQueries,
                        icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.queries,
                    ),
                )
            }

            if (onClickCategoryActions != null) {
                actions.add(
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_clear_category),
                        onClick = onClickCategoryActions,
                        icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.delete,
                        destructive = true,
                    ),
                )
            }

            // P2.5: while searching, the search options take the place of the Library-wide menu.
            if (searchQuery != null) {
                AppBarActions(actions.filterIsInstance<AppBar.Action>())
                eu.kanade.presentation.tsuzuki.library.LibrarySearchOptionsButton()
            } else {
                AppBarActions(actions.toList())
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
internal fun LibrarySelectionToolbar(
    selectedCount: Int,
    onClickUnselectAll: () -> Unit,
    onClickSelectAll: () -> Unit,
    onClickInvertSelection: () -> Unit,
) {
    AppBar(
        titleContent = { Text(text = eu.kanade.presentation.tsuzuki.selection.selectionCountLabel(selectedCount)) },
        actions = {
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = Icons.Outlined.SelectAll,
                        onClick = onClickSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = Icons.Outlined.FlipToBack,
                        onClick = onClickInvertSelection,
                    ),
                ),
            )
        },
        isActionMode = true,
        onCancelActionMode = onClickUnselectAll,
    )
}

@Immutable
data class LibraryToolbarTitle(
    val text: String,
    val numberOfManga: Int? = null,
    /** Tsuzuki themes: the categories the title lets you choose from. */
    val categories: eu.kanade.presentation.tsuzuki.library.LibraryCategories? = null,
)
