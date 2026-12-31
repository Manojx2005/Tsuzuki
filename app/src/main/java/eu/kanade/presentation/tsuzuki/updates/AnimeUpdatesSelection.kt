package eu.kanade.presentation.tsuzuki.updates

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.tsuzuki.anime.AnimeDownloadIndicator
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeUpdateEpisode
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTrackProgressJob
import eu.kanade.tachiyomi.tsuzuki.anime.ui.rememberAnimeCoverUrl
import kotlinx.coroutines.CancellationException
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.ui.res.stringResource as androidStringResource

/** Which bottom-bar actions apply to the selected new episodes (same rules as the book Updates bar). */
internal data class AnimeUpdateSelectionActions(
    val bookmark: Boolean,
    val removeBookmark: Boolean,
    val markSeen: Boolean,
    val markUnseen: Boolean,
    val download: Boolean,
    val delete: Boolean,
)

internal fun animeUpdateSelectionActions(
    selected: List<AnimeUpdateEpisode>,
    status: Map<Long, AnimeDownloadStatus>,
): AnimeUpdateSelectionActions = AnimeUpdateSelectionActions(
    bookmark = selected.any { !it.bookmark },
    removeBookmark = selected.isNotEmpty() && selected.all { it.bookmark },
    markSeen = selected.any { !it.seen },
    markUnseen = selected.any { it.seen || it.lastSecondSeen > 0 },
    download = selected.any { status[it.episodeId] == null || status[it.episodeId] == AnimeDownloadStatus.Failed },
    delete = selected.any { status[it.episodeId] == AnimeDownloadStatus.Saved },
)

/** Select all / invert, keeping only ids that are still listed. */
internal fun animeUpdatesSelectAll(entries: List<AnimeUpdateEpisode>): Set<Long> =
    entries.mapTo(linkedSetOf()) { it.episodeId }

internal fun animeUpdatesInvert(entries: List<AnimeUpdateEpisode>, selected: Set<Long>): Set<Long> =
    entries.mapNotNullTo(linkedSetOf()) { it.episodeId.takeUnless { id -> id in selected } }

/** Marks episodes watched or unwatched and, outside incognito, sends the newest watched episode to trackers. */
internal suspend fun markAnimeUpdatesSeen(
    context: Context,
    store: AnimeLibraryStore,
    ids: Set<Long>,
    seen: Boolean,
    track: Boolean,
) {
    val changed = store.setEpisodesSeen(ids, seen)
    if (!seen || !track) return
    changed.filter { it.episodeNumber.isFinite() }
        .groupBy { it.animeId }
        .values
        .mapNotNull { episodes -> episodes.maxByOrNull { it.episodeNumber } }
        .forEach { AnimeTrackProgressJob.enqueue(context, it) }
}

/** Queues the episodes for download, one call per anime with its source and title (as the details screen does). */
internal suspend fun queueAnimeUpdates(
    store: AnimeLibraryStore,
    downloads: AnimeDownloads,
    episodes: List<AnimeUpdateEpisode>,
    unwatchedOnly: Boolean = false,
): Boolean {
    if (episodes.isEmpty()) return true
    val sources = Injekt.get<AnimeSourceManager>()
    var savedAll = true
    for ((animeId, items) in episodes.groupBy { it.animeId }) {
        try {
            val anime = checkNotNull(store.getAnime(animeId))
            val ids = items.mapTo(hashSetOf()) { it.episodeId }
            val list = store.getEpisodes(animeId).filter { it.id in ids }
            val eligible = if (unwatchedOnly) list.filterNot { it.seen } else list
            if (eligible.isNotEmpty()) {
                val sourceName = sources.get(anime.source)?.source?.name ?: sources.stub(anime.source)?.name ?: ""
                downloads.enqueueAndAwait(anime.source, sourceName, anime.title, eligible)
            }
            if (list.size != ids.size) savedAll = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            savedAll = false
            eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog.w("Could not queue new episodes of anime $animeId", e)
        }
    }
    return savedAll
}

/** A new episode as the tile the book updates use, or as a row of the tablet's list ([listRow]). */
@Composable
internal fun AnimeUpdateTile(
    entry: AnimeUpdateEpisode,
    selected: Boolean,
    downloadStatus: AnimeDownloadStatus?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onDownload: ((ChapterDownloadAction) -> Unit)?,
    modifier: Modifier = Modifier,
    /** The update shown in the tablet preview pane. */
    highlighted: Boolean = false,
    listRow: Boolean = false,
    showDownload: Boolean = true,
    onClickCover: (() -> Unit)? = null,
) {
    val cover = rememberAnimeCoverUrl(entry.animeId, entry.coverUrl) ?: entry.previewUrl
    val download: (@Composable () -> Unit)? = if (showDownload) {
        {
            AnimeDownloadIndicator(
                episodeId = entry.episodeId,
                status = downloadStatus,
                enabled = onDownload != null,
                onAction = { onDownload?.invoke(it) },
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    } else {
        null
    }
    if (listRow) {
        TsuzukiUpdateListRow(
            title = entry.title,
            subtitle = entry.name,
            cover = cover,
            done = entry.seen,
            doneLabel = androidStringResource(R.string.tsz_anime_watched),
            saved = downloadStatus == AnimeDownloadStatus.Saved,
            highlighted = highlighted,
            selected = selected,
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = modifier,
            trailing = download,
        )
        return
    }
    TsuzukiUpdateTile(
        title = entry.title,
        name = entry.name,
        cover = cover,
        done = entry.seen,
        bookmark = entry.bookmark,
        progress = entry.lastSecondSeen.takeIf { !entry.seen && it > 0 }?.let(DateUtils::formatElapsedTime),
        selected = selected,
        onClick = onClick,
        onLongClick = onLongClick,
        onClickCover = onClickCover,
        newLabel = stringResource(MR.strings.tsz_updates_new),
        modifier = modifier,
    ) { download?.invoke() }
}
