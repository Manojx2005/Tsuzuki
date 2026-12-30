package eu.kanade.tachiyomi.tsuzuki.anime.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuItem
import eu.kanade.presentation.theme.tsuzuki.TsuzukiProgressBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.theme.tsuzuki.tsuzukiSelectedTile
import eu.kanade.presentation.tsuzuki.anime.AnimeDownloadIndicator
import eu.kanade.presentation.tsuzuki.details.TsuzukiFilterGroup
import eu.kanade.presentation.tsuzuki.details.TsuzukiFilterRow
import eu.kanade.presentation.tsuzuki.details.TsuzukiListFilterSheet
import eu.kanade.presentation.tsuzuki.details.TsuzukiResumeTile
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeDisplay
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeSort
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.isExcludedAnimeGroup
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import tachiyomi.presentation.core.i18n.stringResource as mokoStringResource

@Composable
internal fun AnimeResumeTile(episode: Episode, enabled: Boolean, onPlay: () -> Unit) {
    val resuming = episode.lastSecondSeen > 0
    val number = episode.displayNumber()
    val label = when {
        number == null -> mokoStringResource(if (resuming) MR.strings.tsz_resume else MR.strings.tsz_start)
        resuming -> stringResource(R.string.tsz_anime_resume_episode, number)
        else -> stringResource(R.string.tsz_anime_play_episode, number)
    }
    TsuzukiResumeTile(
        label = label,
        detail = null,
        progress = episode.playFraction.takeIf { episode.totalSeconds > 0 },
        onClick = onPlay,
        enabled = enabled,
        trailing = {
            if (resuming) {
                Text(
                    DateUtils.formatElapsedTime(episode.lastSecondSeen),
                    color = TsuzukiTheme.tokens.dotOn,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
    )
}

@Composable
internal fun AnimeEpisodeTile(
    source: AnimeSource,
    episode: Episode,
    coverUrl: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onSelect: () -> Unit,
    onMarkSeen: (Boolean) -> Unit,
    onBookmark: (Boolean) -> Unit,
    onMarkPrevious: () -> Unit,
    downloadStatus: AnimeDownloadStatus?,
    showNumberOnly: Boolean = false,
    selectionMode: Boolean = false,
    onOptions: (() -> Unit)? = null,
    onDownload: (ChapterDownloadAction) -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    var menu by remember { mutableStateOf(false) }
    val meta = listOfNotNull(
        episode.scanlator?.takeIf(String::isNotBlank),
        episode.dateUpload.takeIf { it > 0 }?.let { DateFormat.getDateInstance().format(Date(it)) },
        stringResource(R.string.tsz_anime_filler).takeIf { episode.fillermark },
        stringResource(R.string.tsz_anime_watched).takeIf { episode.seen },
    )
    val number = episode.displayNumber()
    val title = when {
        number == null -> episode.name
        showNumberOnly -> stringResource(R.string.tsz_anime_history_episode, number)
        else -> stringResource(R.string.tsz_anime_episode_title, number, episode.name)
    }
    // AP-PHONE-F2: like the book chapter row, a selected row is marked by its tile (accent tint and outline), not by
    // an extra check column, so the title and the one-line meta keep the width while selecting.
    val shape = RoundedCornerShape(EpisodeTileRadius)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(shape)
            .background(tokens.tile)
            .then(tokens.tileBorder?.let { Modifier.border(1.dp, it, shape) } ?: Modifier)
            .tsuzukiSelectedTile(selected, shape)
            .combinedClickable(enabled = enabled, role = Role.Button, onClick = onClick, onLongClick = onSelect)
            .semantics { this.selected = selected }
            .padding(10.dp),
    ) {
        val thumbnailWidth = animeEpisodeThumbnailWidth(maxWidth.value).dp
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            eu.kanade.tachiyomi.tsuzuki.anime.preview.AnimeEpisodeThumbnail(
                sourceId = source.id,
                episode = episode,
                coverUrl = coverUrl,
                modifier = Modifier.size(thumbnailWidth, thumbnailWidth * 9 / 16),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // The marks of a chapter row: a dot while not watched, then the bookmark.
                    if (!episode.seen) Box(Modifier.size(8.dp).clip(CircleShape).background(tokens.accent))
                    if (episode.bookmark) {
                        Icon(
                            Icons.Filled.Bookmark,
                            stringResource(R.string.tsz_anime_bookmark),
                            Modifier.size(16.dp),
                            tint = tokens.accent,
                        )
                    }
                    Text(
                        title,
                        color = if (episode.seen && !selected) tokens.mutedText else tokens.dotOn,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (meta.isNotEmpty()) {
                    Text(
                        meta.joinToString(" · "),
                        color = if (selected) tokens.dotOn else tokens.mutedText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Rows that show only the number keep the summary out too: it gives away as much as a title does.
                episode.summary?.takeIf { it.isNotBlank() && !showNumberOnly }?.let { summary ->
                    Text(
                        summary.trim(),
                        color = tokens.mutedText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (episode.totalSeconds > 0 && episode.lastSecondSeen > 0 && !episode.seen) {
                    TsuzukiProgressBar(progress = episode.playFraction, dots = 18, thickness = 4.dp)
                }
            }
            AnimeDownloadIndicator(
                episodeId = episode.id,
                status = downloadStatus,
                enabled = enabled && !selectionMode,
                onAction = onDownload,
            )
            if (!selectionMode) {
                Box {
                    IconButton(onClick = { menu = true }, enabled = enabled) {
                        Icon(Icons.Outlined.MoreVert, mokoStringResource(MR.strings.label_more), tint = tokens.dotOn)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        AnimeEpisodeActions(
                            seen = episode.seen,
                            bookmarked = episode.bookmark,
                            onMarkSeen = {
                                menu = false
                                onMarkSeen(it)
                            },
                            onBookmark = {
                                menu = false
                                onBookmark(it)
                            },
                            onMarkPrevious = {
                                menu = false
                                onMarkPrevious()
                            },
                            onOptions = onOptions?.let { open ->
                                {
                                    menu = false
                                    open()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AnimeEpisodeActions(
    seen: Boolean,
    bookmarked: Boolean,
    onMarkSeen: (Boolean) -> Unit,
    onBookmark: (Boolean) -> Unit,
    onMarkPrevious: (() -> Unit)?,
    onOptions: (() -> Unit)? = null,
) {
    if (onOptions != null) {
        TsuzukiMenuItem(text = stringResource(R.string.tsz_anime_more_options), onClick = onOptions)
    }
    TsuzukiMenuItem(
        text = stringResource(if (seen) R.string.tsz_anime_mark_unseen else R.string.tsz_anime_mark_seen),
        onClick = { onMarkSeen(!seen) },
    )
    TsuzukiMenuItem(
        text = stringResource(if (bookmarked) R.string.tsz_anime_unbookmark else R.string.tsz_anime_bookmark),
        onClick = { onBookmark(!bookmarked) },
    )
    if (onMarkPrevious != null) {
        TsuzukiMenuItem(text = stringResource(R.string.tsz_anime_mark_previous), onClick = onMarkPrevious)
    }
}

/** The chapters sheet of a book, for episodes. Changes apply immediately. */
@Composable
internal fun AnimeEpisodeFilterSheet(
    display: AnimeEpisodeDisplay,
    groups: List<String>,
    excludedGroups: Set<String>,
    onDismiss: () -> Unit,
    canMarkUntilLastWatched: Boolean,
    onMarkUntilLastWatched: () -> Unit,
    onSetAsDefault: () -> Unit,
    onReset: () -> Unit,
    onSave: (AnimeEpisodeDisplay, Set<String>) -> Unit,
) {
    fun save(changed: AnimeEpisodeDisplay) = onSave(changed, excludedGroups)
    TsuzukiListFilterSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.tsz_anime_player_episodes),
        menu = { closeMenu ->
            TsuzukiMenuItem(
                text = mokoStringResource(MR.strings.set_chapter_settings_as_default),
                onClick = {
                    closeMenu()
                    onSetAsDefault()
                },
            )
            TsuzukiMenuItem(
                text = mokoStringResource(MR.strings.action_reset),
                onClick = {
                    closeMenu()
                    onReset()
                },
            )
            TsuzukiSectionLabel(mokoStringResource(MR.strings.tsz_chapter_filter_sort_method))
            listOf(
                AnimeEpisodeSort.SOURCE to mokoStringResource(MR.strings.sort_by_source),
                AnimeEpisodeSort.NUMBER to stringResource(R.string.tsz_anime_episode_number),
                AnimeEpisodeSort.UPLOAD_DATE to mokoStringResource(MR.strings.tsz_chapter_filter_upload_date),
            ).forEach { (sort, label) ->
                DropdownMenuItem(
                    text = { Text(tsuzukiMenuLabel(label)) },
                    trailingIcon = if (display.sort == sort) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = {
                        closeMenu()
                        save(display.copy(sort = sort))
                    },
                )
            }
        },
        filters = {
            TsuzukiFilterGroup {
                // "Watched", the mirror of the stored unwatched filter (only watched = hide unwatched).
                TsuzukiFilterRow(stringResource(R.string.tsz_anime_watched), display.unseen.mirrored()) {
                    save(display.copy(unseen = it.mirrored()))
                }
                TsuzukiFilterRow(mokoStringResource(MR.strings.tsz_chapter_filter_saved), display.downloaded) {
                    save(display.copy(downloaded = it))
                }
                TsuzukiFilterRow(mokoStringResource(MR.strings.action_filter_bookmarked), display.bookmarked) {
                    save(display.copy(bookmarked = it))
                }
            }
            if (groups.isNotEmpty()) {
                TsuzukiSectionLabel(stringResource(R.string.tsz_anime_exclude_groups))
                TsuzukiFilterGroup {
                    groups.forEach { group ->
                        val excluded = group.isExcludedAnimeGroup(excludedGroups)
                        TsuzukiFilterRow(group, if (excluded) TriState.ENABLED_NOT else TriState.DISABLED) {
                            onSave(
                                display,
                                if (excluded) {
                                    excludedGroups.filterNot { it.equals(group, ignoreCase = true) }.toSet()
                                } else {
                                    excludedGroups + group
                                },
                            )
                        }
                    }
                }
            }
        },
        byUploadDate = display.sort == AnimeEpisodeSort.UPLOAD_DATE,
        descending = !display.ascending,
        onSort = { byUploadDate, newest -> save(display.sortedBy(byUploadDate, newest)) },
        showAs = if (display.showNumberOnly) 1 else 0,
        onShowAs = { save(display.copy(showNumberOnly = it == 1)) },
        markLabel = stringResource(R.string.tsz_anime_mark_until_last_watched),
        showAsLabels = listOf(
            stringResource(R.string.tsz_anime_show_titles),
            stringResource(R.string.tsz_anime_show_numbers),
        ),
        markEnabled = canMarkUntilLastWatched,
        onMark = onMarkUntilLastWatched,
    )
}

/** What the sheet's Newest, Oldest and Upload date stand for; the first two keep sorting by source or by number. */
internal fun AnimeEpisodeDisplay.sortedBy(byUploadDate: Boolean, newest: Boolean): AnimeEpisodeDisplay = copy(
    sort = when {
        byUploadDate -> AnimeEpisodeSort.UPLOAD_DATE
        sort == AnimeEpisodeSort.UPLOAD_DATE -> AnimeEpisodeSort.SOURCE
        else -> sort
    },
    ascending = !newest,
)

/** As the chapter rows. */
internal val EpisodeTileRadius = 16.dp

/**
 * AP-PHONE-F2: width in dp of an episode row's 16:9 preview for a row content width [rowWidthDp]: about a quarter of
 * the row, 72 dp at the least and the old 104 dp at the most, so narrow rows (phones, the tablet's right pane) keep
 * room for the title.
 */
internal fun animeEpisodeThumbnailWidth(rowWidthDp: Float): Float =
    (rowWidthDp * THUMBNAIL_WIDTH_FRACTION).coerceIn(THUMBNAIL_MIN_WIDTH, THUMBNAIL_MAX_WIDTH)

internal const val THUMBNAIL_WIDTH_FRACTION = 0.26f
internal const val THUMBNAIL_MIN_WIDTH = 72f
internal const val THUMBNAIL_MAX_WIDTH = 104f

private val Episode.playFraction: Float
    get() = if (totalSeconds > 0) (lastSecondSeen.toFloat() / totalSeconds).coerceIn(0f, 1f) else 0f

private fun Episode.displayNumber(): String? = episodeNumber.takeIf { it.isFinite() && it >= 0 }?.let {
    NumberFormat.getNumberInstance().apply { isGroupingUsed = false }.format(it)
}

private fun TriState.mirrored(): TriState = when (this) {
    TriState.DISABLED -> TriState.DISABLED
    TriState.ENABLED_IS -> TriState.ENABLED_NOT
    TriState.ENABLED_NOT -> TriState.ENABLED_IS
}
