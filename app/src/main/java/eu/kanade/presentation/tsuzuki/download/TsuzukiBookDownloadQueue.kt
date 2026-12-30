package eu.kanade.presentation.tsuzuki.download

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons
import eu.kanade.presentation.tsuzuki.components.errorHeading
import eu.kanade.presentation.tsuzuki.novel.chapterTitleOrNumber
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.tsuzuki.error.errorCopyForUi
import eu.kanade.tachiyomi.tsuzuki.error.redactErrorText
import eu.kanade.tachiyomi.ui.download.DownloadQueueViewModel
import eu.kanade.tachiyomi.ui.download.NovelDownloadItem
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource

/** The state of every queued chapter by chapter id, while [observe]. */
@Composable
internal fun rememberQueueStatuses(downloads: List<Download>, observe: Boolean): Map<Long, Download.State> {
    if (!observe || downloads.isEmpty()) return emptyMap()
    val initial = remember(downloads) { downloads.associate { it.chapterId to it.status } }
    val statuses = remember(downloads) {
        combine(downloads.map { it.statusFlow }) { values ->
            downloads.indices.associate { downloads[it].chapterId to values[it] }
        }.conflate().flowOn(Dispatchers.Default)
    }
    return statuses.collectAsState(initial).value
}

/**
 * The Novels and Manga tabs. [downloads] are the chapters the filter shows and [all] every one of the tab, so a
 * series moves or is cancelled as a whole. [novels] adds how far each novel is.
 */
@Composable
internal fun TsuzukiBookDownloadQueue(
    downloads: List<Download>,
    all: List<Download>,
    statuses: Map<Long, Download.State>,
    novels: List<NovelDownloadItem>?,
    canReorder: Boolean,
    contentPadding: PaddingValues,
    viewModel: DownloadQueueViewModel,
) {
    val context = LocalContext.current
    val pausedNovels by viewModel.pausedNovelMangaIds.collectAsState()
    val running by viewModel.isDownloaderRunning.collectAsState()
    val pausedSources by viewModel.pausedMangaSourceIds.collectAsState(initial = emptySet())
    val novelsById = remember(novels) { novels?.associateBy(NovelDownloadItem::mangaId) }
    val failed = remember(all, statuses) { all.filter { statuses[it.chapterId] == Download.State.ERROR } }
    // Grouped once: a novel queue can hold thousands of chapters.
    val seriesById = remember(all) { all.groupBy(Download::mangaId) }
    val failedById = remember(failed) { failed.groupBy(Download::mangaId) }
    val errorLabel = stringResource(MR.strings.download_notifier_title_error)

    val groups = downloads.groupBy(Download::mangaId).map { (mangaId, shown) ->
        val first = shown.first()
        val sourceId = first.source.id
        val series = seriesById[mangaId].orEmpty()
        val seriesFailed = failedById[mangaId].orEmpty()
        val novel = novelsById?.get(mangaId)
        val paused = if (novels != null) mangaId in pausedNovels else sourceId in pausedSources
        val pauseLabel = stringResource(if (paused) MR.strings.action_resume else MR.strings.action_pause)
        val actions = buildList {
            add(
                QueueAction(
                    // Manga pauses a whole source, so the entry names it.
                    label = if (novels != null) pauseLabel else "$pauseLabel · ${first.source.name}",
                    icon = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                ) {
                    when {
                        novels == null -> viewModel.setMangaSourcePaused(sourceId, !paused)
                        paused -> viewModel.resumeNovelGroup(mangaId)
                        else -> viewModel.pauseNovelGroup(mangaId)
                    }
                },
            )
            if (canReorder && seriesById.size > 1) {
                add(
                    QueueAction(stringResource(MR.strings.action_move_to_top_all_for_series)) {
                        viewModel.reorder(series + all.filterNot { it.mangaId == mangaId })
                    },
                )
                add(
                    QueueAction(stringResource(MR.strings.action_move_to_bottom_all_for_series)) {
                        viewModel.reorder(all.filterNot { it.mangaId == mangaId } + series)
                    },
                )
            }
            if (seriesFailed.isNotEmpty()) {
                add(
                    QueueAction(stringResource(MR.strings.action_retry), TsuzukiMenuIcons.refresh) {
                        viewModel.retryFailedDownloads(seriesFailed)
                    },
                )
                val unknown = stringResource(MR.strings.unknown_error)
                add(
                    QueueAction(stringResource(TDMR.strings.novel_downloads_copy_error), TsuzukiMenuIcons.duplicates) {
                        val report = seriesFailed.joinToString("\n\n") {
                            context.chapterTitleOrNumber(it.chapterName, it.chapterNumber) + "\n" +
                                (it.error ?: unknown)
                        }
                        context.copyToClipboard(
                            errorLabel,
                            redactErrorText(report),
                        )
                    },
                )
            }
            add(
                QueueAction(stringResource(MR.strings.cancel_all_for_series), TsuzukiMenuIcons.cancel, danger = true) {
                    viewModel.cancel(series)
                },
            )
        }
        QueueGroup(
            key = mangaId.toString(),
            title = first.mangaTitle,
            source = first.source.name,
            summary = novel?.let {
                stringResource(TDMR.strings.novel_downloads_chapters_format, it.downloadedChapters, it.totalChapters)
            },
            rows = shown.map { download ->
                val status = statuses[download.chapterId] ?: download.status
                QueueRow(
                    id = download.chapterId,
                    title = context.chapterTitleOrNumber(download.chapterName, download.chapterNumber),
                    state = { bookRowState(download, paused || !running) },
                    onRemove = { viewModel.cancel(listOf(download)) },
                    movable = canReorder,
                    important = status == Download.State.DOWNLOADING || status == Download.State.ERROR,
                    onRetry = { viewModel.retryFailedDownloads(listOf(download)) },
                )
            },
            actions = actions,
            onReorder = { ids ->
                val byId = series.associateBy(Download::chapterId)
                viewModel.reorder(ids.mapNotNull(byId::get))
            },
            onMove = { id, top ->
                // Manga of one source download one after another; a novel only waits for its own chapters.
                val queue = if (novels != null) series else all.filter { it.source.id == sourceId }
                val (moving, rest) = queue.partition { it.chapterId == id }
                viewModel.reorder(if (top) moving + rest else rest + moving)
            },
        )
    }
    TsuzukiQueueList(
        groups = groups,
        contentPadding = contentPadding,
        onRetryFailed = { viewModel.retryFailedDownloads(failed) }.takeIf { failed.isNotEmpty() },
        onClearFailed = { viewModel.cancel(failed) }.takeIf { failed.isNotEmpty() },
    )
}

@Composable
private fun bookRowState(download: Download, paused: Boolean): QueueRowState {
    val context = LocalContext.current
    val status by download.statusFlow.collectAsState()
    val progress by remember(download) { download.progressFlow }.collectAsState(initial = download.progress)
    return when (status) {
        Download.State.DOWNLOADING -> QueueRowState(
            progress = progress / 100f,
            // A novel chapter is a single page: it has no part-way progress to show.
            label = if (progress > 0) {
                stringResource(MR.strings.downloading_with_progress, progress)
            } else {
                stringResource(MR.strings.ext_downloading)
            },
        )
        Download.State.ERROR -> {
            val error = download.error?.takeIf(String::isNotBlank)
            val copy = remember(error) { error?.let { errorCopyForUi(IllegalStateException(it)) } }
            QueueRowState(
                progress = progress / 100f,
                label = copy?.let(context::errorHeading) ?: stringResource(MR.strings.download_notifier_title_error),
                failed = true,
                details = error,
            )
        }
        Download.State.DOWNLOADED -> QueueRowState(1f, stringResource(MR.strings.label_downloaded))
        else -> QueueRowState(
            progress = progress / 100f,
            label = stringResource(if (paused) MR.strings.paused else MR.strings.tsz_downloads_queued),
        )
    }
}
