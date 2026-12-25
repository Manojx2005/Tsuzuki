package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import eu.kanade.presentation.manga.components.MangaBottomActionMenu
import eu.kanade.presentation.tsuzuki.selection.LocalSelectionEpisodes
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import tachiyomi.domain.items.episode.model.Episode

@Composable
internal fun AnimeDetailsSelectionBar(
    ui: AnimeDetailsUiState,
    selected: List<Episode>,
    ordered: () -> List<Episode>,
    downloadStatuses: Map<Long, AnimeDownloadStatus>,
    downloads: AnimeDownloads,
    mutate: (suspend () -> Unit) -> Unit,
    bookmark: suspend (Set<Long>, Boolean) -> Unit,
    markSeen: suspend (Set<Long>, Boolean) -> Unit,
    markPrevious: (Episode) -> Unit,
    enqueue: (List<Episode>) -> Unit,
) {
    // AP6: the shared selection bar of the book chapter list.
    val ids = selected.mapTo(mutableSetOf(), Episode::id)
    fun act(block: suspend () -> Unit) = mutate {
        block()
        ui.selection = longArrayOf()
    }
    CompositionLocalProvider(LocalSelectionEpisodes provides true) {
        MangaBottomActionMenu(
            visible = selected.isNotEmpty() && !ui.saving,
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
                val chosen = ordered().filter { it.id in ids }
                chosen.filter { downloadStatuses[it.id] == AnimeDownloadStatus.Failed }
                    .forEach { downloads.retry(it.id) }
                enqueue(chosen.filter { downloadStatuses[it.id] == null })
                ui.selection = longArrayOf()
            }.takeIf {
                selected.any {
                    downloadStatuses[it.id] == null || downloadStatuses[it.id] == AnimeDownloadStatus.Failed
                }
            },
            onDeleteClicked = {
                selected.filter { downloadStatuses[it.id] == AnimeDownloadStatus.Saved }
                    .forEach { downloads.remove(it.id) }
                ui.selection = longArrayOf()
            }.takeIf { selected.any { downloadStatuses[it.id] == AnimeDownloadStatus.Saved } },
        )
    }
}
