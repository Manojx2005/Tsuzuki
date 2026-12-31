package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.anime.runAction
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodes
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import kotlinx.coroutines.launch
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.TwoPanelBox
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.SECONDARY_ALPHA
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.ui.res.stringResource as androidStringResource

@Composable
internal fun AnimeDetailsEpisodeList(
    padding: PaddingValues,
    details: AnimeDetailsState,
    ui: AnimeDetailsUiState,
    episodeState: AnimeEpisodes,
    episodesLoaded: Boolean,
    filtered: List<Episode>,
    seasons: List<Anime>,
    gaps: List<AnimeEpisodeGap>,
    rows: List<AnimeEpisodeRow>,
    excludedGroups: Set<String>,
    downloadStatuses: Map<Long, AnimeDownloadStatus>,
    selected: List<Episode>,
    entry: RegisteredAnimeSource,
    animeTitle: String,
    coverUrl: String?,
    downloads: AnimeDownloads,
    onRefresh: () -> Unit,
    mutate: (suspend () -> Unit) -> Unit,
    markSeen: suspend (Set<Long>, Boolean) -> Unit,
    bookmark: suspend (Set<Long>, Boolean) -> Unit,
    play: (Episode) -> Unit,
    markPrevious: (Episode) -> Unit,
    toggleSelection: (Long, Boolean) -> Unit,
    enqueue: (List<Episode>) -> Unit,
    overview: LazyListScope.(Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    PullRefresh(
        refreshing = details.refreshing,
        enabled = selected.isEmpty(),
        onRefresh = onRefresh,
        indicatorPadding = padding,
    ) {
        fun LazyListScope.episodes() {
            if (episodeState.items.isNotEmpty() || episodeState.groups.isNotEmpty()) {
                item {
                    Row(
                        // Opens the filters, as the chapter count of a book does.
                        Modifier.fillMaxWidth()
                            .clickable(enabled = !ui.saving) { ui.showFilter = true }
                            .heightIn(min = 48.dp)
                            .padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                tsuzukiMenuLabel(
                                    stringResource(
                                        MR.strings.tsz_anime_episode_progress,
                                        episodeState.items.count(Episode::seen),
                                        episodeState.items.size,
                                    ),
                                ),
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            val missing = gaps.sumOf { it.count }
                            if (missing > 0) {
                                Text(
                                    tsuzukiMenuLabel(
                                        pluralStringResource(R.plurals.tsz_anime_more_missing, missing, missing),
                                    ),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = SECONDARY_ALPHA),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        if (episodeState.groups.isNotEmpty()) {
                            TsuzukiPill(
                                text = androidStringResource(R.string.tsz_anime_exclude_groups),
                                selected = excludedGroups.isNotEmpty(),
                                count = excludedGroups.size.takeIf { it > 0 },
                                role = Role.Button,
                                onClick = { if (!ui.saving) ui.showFilter = true },
                            )
                        }
                    }
                }
            }
            if (episodesLoaded && filtered.isEmpty() && seasons.isEmpty() && !details.refreshing &&
                details.refreshError == null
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
                        enabled = !ui.saving && selected.isEmpty(),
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
                            selected = episode.id in ui.selection,
                            selectionMode = selected.isNotEmpty(),
                            enabled = !ui.saving,
                            onClick = { if (selected.isEmpty()) play(episode) else toggleSelection(episode.id, false) },
                            onSelect = { toggleSelection(episode.id, true) },
                            onMarkSeen = { mutate { markSeen(setOf(episode.id), it) } },
                            onBookmark = { mutate { bookmark(setOf(episode.id), it) } },
                            onMarkPrevious = { markPrevious(episode) },
                            downloadStatus = status,
                            onOptions = { ui.optionsForId = episode.id },
                            onDownload = { action ->
                                scope.launch {
                                    downloads.runAction(action, episode.id, status) {
                                        downloads.enqueueAndAwait(
                                            entry.source.id,
                                            entry.source.name,
                                            animeTitle,
                                            listOf(episode),
                                        )
                                    }
                                }
                            },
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
                            overview(true)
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
                    overview(false)
                    episodes()
                }
            }
        }
    }
}

/** Episode rows that arrive after the details screen fade in over this long. */
private const val EPISODE_FADE_IN_MS = 150
