package eu.kanade.presentation.tsuzuki.download

import android.text.format.Formatter
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadEntry
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadProgress
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.ui.res.stringResource as androidStringResource

/** The Anime tab: the same list as novels and manga, plus the episodes already on the device. */
@Composable
internal fun TsuzukiAnimeDownloadQueue(
    downloads: AnimeDownloads,
    entries: List<AnimeDownloadEntry>,
    canReorder: Boolean,
    contentPadding: PaddingValues,
) {
    val queue by downloads.state.collectAsState()
    val context = LocalContext.current
    var delete by remember { mutableStateOf<AnimeDownloadEntry?>(null) }
    val downloadedLabel = stringResource(MR.strings.label_downloaded)
    val progress = downloads.progress.collectAsState()
    val activeId by remember { derivedStateOf { progress.value?.first } }
    val groups = entries.groupBy { it.sourceId to it.animeId }.map { (key, shown) ->
        val series = queue.entries.filter { it.sourceId == key.first && it.animeId == key.second }
        val savedBytes = series.filter { it.status == AnimeDownloadStatus.Saved }.sumOf(AnimeDownloadEntry::bytes)
        val waiting = series.filter { it.status == AnimeDownloadStatus.Queued }
        val otherWaiting = queue.entries.any { it.status == AnimeDownloadStatus.Queued && it !in waiting }
        QueueGroup(
            key = "${key.first}-${key.second}",
            title = shown.first().animeTitle,
            source = shown.first().sourceName,
            summary = savedBytes.takeIf { it > 0 }
                ?.let { "$downloadedLabel · ${Formatter.formatShortFileSize(context, it)}" },
            rows = shown.map { entry ->
                QueueRow(
                    id = entry.episodeId,
                    title = entry.episodeTitle,
                    state = { animeRowState(downloads, entry, queue.paused) },
                    onRemove = when (entry.status) {
                        AnimeDownloadStatus.Removing -> null
                        AnimeDownloadStatus.Saved -> {
                            { delete = entry }
                        }
                        else -> {
                            { downloads.remove(entry.episodeId) }
                        }
                    },
                    saved = entry.status == AnimeDownloadStatus.Saved,
                    movable = canReorder && entry.status == AnimeDownloadStatus.Queued,
                    important = entry.episodeId == activeId || entry.status == AnimeDownloadStatus.Failed,
                    onRetry = { downloads.retry(entry.episodeId) },
                )
            },
            actions = buildList {
                val ids = waiting.map(AnimeDownloadEntry::episodeId)
                if (canReorder && waiting.isNotEmpty() && otherWaiting) {
                    add(
                        QueueAction(stringResource(MR.strings.action_move_to_top_all_for_series)) {
                            downloads.moveAll(ids, top = true)
                        },
                    )
                    add(
                        QueueAction(stringResource(MR.strings.action_move_to_bottom_all_for_series)) {
                            downloads.moveAll(ids, top = false)
                        },
                    )
                }
                if (waiting.isNotEmpty()) {
                    add(
                        QueueAction(
                            stringResource(MR.strings.cancel_all_for_series),
                            TsuzukiMenuIcons.cancel,
                            danger = true,
                        ) { ids.forEach(downloads::remove) },
                    )
                }
            },
            onReorder = downloads::reorder,
            onMove = downloads::move,
        )
    }
    TsuzukiQueueList(
        groups = groups,
        contentPadding = contentPadding,
        onRetryFailed = downloads::retryFailed.takeIf { queue.hasFailedEpisodes },
        onClearFailed = downloads::clearFailed.takeIf { queue.hasFailedEpisodes },
    )

    delete?.let { entry ->
        AlertDialog(
            onDismissRequest = { delete = null },
            title = { Text(tsuzukiMenuLabel(androidStringResource(R.string.tsz_anime_delete_download))) },
            text = { Text(tsuzukiMenuLabel(entry.episodeTitle)) },
            confirmButton = {
                TextButton(onClick = {
                    downloads.remove(entry.episodeId)
                    delete = null
                }) {
                    Text(tsuzukiMenuLabel(stringResource(MR.strings.action_delete)))
                }
            },
            dismissButton = {
                TextButton(onClick = { delete = null }) {
                    Text(tsuzukiMenuLabel(stringResource(MR.strings.action_cancel)))
                }
            },
        )
    }
}

@Composable
private fun animeRowState(downloads: AnimeDownloads, entry: AnimeDownloadEntry, paused: Boolean): QueueRowState {
    val context = LocalContext.current
    val progress by downloads.progress.collectAsState()
    val active: AnimeDownloadProgress? = progress?.takeIf { it.first == entry.episodeId }?.second
    val failed = active == null && entry.status == AnimeDownloadStatus.Failed
    val label = when {
        active != null -> {
            val size = Formatter.formatShortFileSize(context, active.completed)
            active.total?.let { "$size / ${Formatter.formatShortFileSize(context, it)}" } ?: size
        }
        entry.status == AnimeDownloadStatus.Saved -> Formatter.formatShortFileSize(context, entry.bytes)
        failed -> stringResource(MR.strings.download_notifier_title_error)
        entry.status == AnimeDownloadStatus.Removing -> stringResource(MR.strings.action_delete)
        paused -> stringResource(MR.strings.paused)
        else -> stringResource(MR.strings.tsz_downloads_queued)
    }
    return QueueRowState(
        progress = if (entry.status == AnimeDownloadStatus.Saved) 1f else active?.fraction ?: 0f,
        label = label,
        failed = failed,
    )
}
