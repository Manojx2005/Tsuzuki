package eu.kanade.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.launch
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.TabText
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun TabbedScreen(
    titleRes: StringResource,
    tabs: List<TabContent>,
    state: PagerState = rememberPagerState { tabs.size },
    searchQuery: String? = null,
    tabsHeader: (@Composable (currentPage: Int, onSelectPage: (Int) -> Unit) -> Unit)? = null,
    onChangeSearchQuery: (String?) -> Unit = {},
    /** Tsuzuki: takes the title's place; actions that no longer fit beside it go to the menu. */
    titleContent: (@Composable () -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentPage = state.currentPage.coerceIn(0, tabs.lastIndex)
    val onSelectPage: (Int) -> Unit = { index ->
        if (index in tabs.indices) scope.launch { state.animateScrollToPage(index) }
    }

    Scaffold(
        topBar = {
            val tab = tabs[currentPage]
            val searchEnabled = tab.searchEnabled

            SearchToolbar(
                titleContent = titleContent ?: { AppBarTitle(stringResource(titleRes)) },
                searchEnabled = searchEnabled,
                searchQuery = if (searchEnabled) searchQuery else null,
                onChangeSearchQuery = onChangeSearchQuery,
                actions = {
                    AppBarActions(
                        if (titleContent == null) {
                            tab.actions
                        } else {
                            eu.kanade.presentation.tsuzuki.browse.compactBrowseActions(tab.actions, searchEnabled)
                        },
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        Column(
            modifier = Modifier.padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            ),
        ) {
            if (tabsHeader != null) {
                eu.kanade.presentation.tsuzuki.browse.TsuzukiPagerHeader(state, tabs.size, scope, tabsHeader)
            } else if (eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens.style !=
                eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
            ) {
                // Tsuzuki themes: tabs as pills (board "Browse").
                eu.kanade.presentation.theme.tsuzuki.TsuzukiPillRow(
                    labels = tabs.map { stringResource(it.titleRes) },
                    counts = tabs.map { it.badgeNumber },
                    selected = currentPage,
                    onClick = onSelectPage,
                )
            } else {
                PrimaryScrollableTabRow(
                    selectedTabIndex = currentPage,
                    edgePadding = 0.dp,
                    modifier = Modifier.zIndex(1f),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = currentPage == index,
                            onClick = { onSelectPage(index) },
                            text = { TabText(text = stringResource(tab.titleRes), badgeCount = tab.badgeNumber) },
                            unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            HorizontalPager(
                modifier = Modifier.fillMaxSize(),
                state = state,
                verticalAlignment = Alignment.Top,
            ) { page ->
                tabs[page].content(
                    PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    snackbarHostState,
                )
            }
        }
    }
}

data class TabContent(
    val titleRes: StringResource,
    val badgeNumber: Int? = null,
    val searchEnabled: Boolean = false,
    val actions: List<AppBar.AppBarAction> = listOf(),
    val content: @Composable (contentPadding: PaddingValues, snackbarHostState: SnackbarHostState) -> Unit,
)
