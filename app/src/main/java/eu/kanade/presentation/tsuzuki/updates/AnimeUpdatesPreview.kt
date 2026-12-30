package eu.kanade.presentation.tsuzuki.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeUpdateEpisode
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.ui.rememberAnimeCoverUrl
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource as mokoStringResource

/** The other new episodes of the same anime as [selected], in list order. */
internal fun otherNewEpisodes(
    entries: List<AnimeUpdateEpisode>,
    selected: AnimeUpdateEpisode,
): List<AnimeUpdateEpisode> =
    entries.filter { it.animeId == selected.animeId && it.episodeId != selected.episodeId }

/**
 * AP9 (board "TabletUpdates", the book `ChapterPreview`): the selected anime update on the right of the tablet
 * Updates list — cover, episode, when it arrived, the anime's other new episodes, and Play / Mark watched /
 * Download / Open anime.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnimeEpisodePreview(
    entry: AnimeUpdateEpisode,
    others: List<AnimeUpdateEpisode>,
    downloadStatus: AnimeDownloadStatus?,
    onSelectOther: (AnimeUpdateEpisode) -> Unit,
    onPlay: () -> Unit,
    onMarkSeen: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onOpenAnime: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                MangaCover.Book(
                    data = rememberAnimeCoverUrl(entry.animeId, entry.coverUrl) ?: entry.previewUrl,
                    modifier = Modifier.width(96.dp),
                    contentDescription = entry.title,
                    onClick = onOpenAnime,
                    generatedTitle = entry.title,
                )
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    PreviewLabel(tsuzukiMenuLabel(mokoStringResource(MR.strings.tsz_updates_preview, entry.title)))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tsuzukiMenuLabel(entry.name),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tsuzukiMenuLabel(relativeTimeSpanString(entry.timestamp)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (others.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                PreviewLabel(tsuzukiMenuLabel(mokoStringResource(MR.strings.tsz_updates_more_new, others.size)))
                Spacer(Modifier.height(4.dp))
                others.forEach { other -> OtherUpdateRow(other.name, other.seen) { onSelectOther(other) } }
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionPill(
                text = tsuzukiMenuLabel(
                    mokoStringResource(
                        if (entry.lastSecondSeen > 0 && !entry.seen) MR.strings.action_resume else MR.strings.tsz_watch,
                    ),
                ),
                primary = true,
                icon = true,
                onClick = onPlay,
            )
            ActionPill(
                text = tsuzukiMenuLabel(
                    stringResource(if (entry.seen) R.string.tsz_anime_mark_unseen else R.string.tsz_anime_mark_seen),
                ),
                onClick = { onMarkSeen(!entry.seen) },
            )
            when (downloadStatus) {
                AnimeDownloadStatus.Saved -> ActionPill(
                    text = tsuzukiMenuLabel(mokoStringResource(MR.strings.tsz_updates_saved)),
                    onClick = {},
                    enabled = false,
                )
                null, AnimeDownloadStatus.Failed -> ActionPill(
                    text = tsuzukiMenuLabel(mokoStringResource(MR.strings.action_download)),
                    onClick = onDownload,
                )
                else -> Unit
            }
            ActionPill(text = tsuzukiMenuLabel(stringResource(R.string.tsz_anime_open_anime)), onClick = onOpenAnime)
        }
    }
}
