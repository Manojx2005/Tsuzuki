package eu.kanade.presentation.tsuzuki.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.ChapterDownloadIndicator
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** An episode's download state as the chapter indicator shows it. */
internal fun AnimeDownloadStatus?.asChapterState(): Download.State = when (this) {
    null -> Download.State.NOT_DOWNLOADED
    AnimeDownloadStatus.Queued, AnimeDownloadStatus.Removing -> Download.State.QUEUE
    AnimeDownloadStatus.Saved -> Download.State.DOWNLOADED
    AnimeDownloadStatus.Failed -> Download.State.ERROR
}

/** The chapter rows' download button on an episode, with the same taps, long presses and menus. */
@Composable
internal fun AnimeDownloadIndicator(
    episodeId: Long,
    status: AnimeDownloadStatus?,
    enabled: Boolean,
    onAction: (ChapterDownloadAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val downloads = remember { Injekt.get<AnimeDownloads>() }
    val percent by remember(downloads, episodeId) {
        downloads.progress
            .map { current -> current?.takeIf { it.first == episodeId }?.second?.fraction.asPercent() }
            .distinctUntilChanged()
    }.collectAsState(0)
    ChapterDownloadIndicator(
        // Files that are being deleted can't be stopped or saved from here.
        enabled = enabled && status != AnimeDownloadStatus.Removing,
        downloadStateProvider = {
            status.asChapterState().let {
                if (it == Download.State.QUEUE && percent > 0) Download.State.DOWNLOADING else it
            }
        },
        downloadProgressProvider = { percent },
        onClick = onAction,
        modifier = modifier,
    )
}

private fun Float?.asPercent(): Int = ((this ?: 0f) * 100).toInt()

/** Does for an episode what the same choice does for a chapter; [enqueue] adds an episode not in the queue yet. */
internal suspend fun AnimeDownloads.runAction(
    action: ChapterDownloadAction,
    episodeId: Long,
    status: AnimeDownloadStatus?,
    enqueue: suspend () -> Unit,
) {
    try {
        when (action) {
            ChapterDownloadAction.START, ChapterDownloadAction.START_NOW -> {
                when (status) {
                    null -> enqueue()
                    AnimeDownloadStatus.Failed -> retryAndAwait(episodeId)
                    else -> Unit
                }
                if (action == ChapterDownloadAction.START_NOW) {
                    move(episodeId, top = true)
                    if (state.value.paused) setPaused(false)
                }
            }
            ChapterDownloadAction.CANCEL, ChapterDownloadAction.DELETE -> remove(episodeId)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // The row keeps its old state, so the button can be tapped again.
        AnimeLog.w("Could not change the download of an episode", e)
    }
}
