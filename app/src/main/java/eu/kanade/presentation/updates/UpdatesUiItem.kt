@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.updates

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.ChapterDownloadIndicator
import eu.kanade.presentation.manga.components.DotSeparatorText
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.tsuzuki.settings.isTsuzukiStyle
import eu.kanade.presentation.tsuzuki.updates.TsuzukiUpdatesLastUpdated
import eu.kanade.presentation.tsuzuki.updates.shownChapterName
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.updates.UpdatesItem
import eu.kanade.tachiyomi.ui.updates.UpdatesNovelGroup
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.ListGroupHeader
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.selectedBackground

internal fun LazyListScope.updatesLastUpdatedItem(
    lastUpdated: Long,
) {
    item(key = "updates-lastUpdated") {
        Box(
            modifier = Modifier
                .animateItem(fadeInSpec = null, fadeOutSpec = null)
                .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        ) {
            if (isTsuzukiStyle()) {
                TsuzukiUpdatesLastUpdated(lastUpdated)
                return@Box
            }
            Text(
                text = stringResource(MR.strings.updates_last_update_info, relativeTimeSpanString(lastUpdated)),
                fontStyle = FontStyle.Italic,
            )
        }
    }
}

internal fun LazyListScope.updatesUiItems(
    uiModels: List<UpdatesUiModel>,
    selectionMode: Boolean,
    onUpdateSelected: (UpdatesItem, Boolean, Boolean) -> Unit,
    onClickCover: (UpdatesItem) -> Unit,
    onClickUpdate: (UpdatesItem) -> Unit,
    onDownloadChapter: (List<UpdatesItem>, ChapterDownloadAction) -> Unit,
    animeSelection: eu.kanade.presentation.tsuzuki.updates.AnimeAllSelection? = null,
) {
    items(
        items = uiModels,
        contentType = {
            when (it) {
                is UpdatesUiModel.Header -> "header"
                is UpdatesUiModel.Item -> "item"
                is UpdatesUiModel.Anime -> "anime"
            }
        },
        key = {
            when (it) {
                is UpdatesUiModel.Header -> "updatesHeader-${it.hashCode()}"
                is UpdatesUiModel.Item -> "updates-${it.item.update.mangaId}-${it.item.update.chapterId}-${it.item.update.dateFetch}"
                is UpdatesUiModel.Anime -> "updates-anime-${it.item.episodeId}"
            }
        },
    ) { item ->
        when (item) {
            is UpdatesUiModel.Header -> {
                if (eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens.style !=
                    eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
                ) {
                    eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel(
                        modifier = Modifier.animateItem(),
                        text = relativeDateText(item.date),
                    )
                } else {
                    ListGroupHeader(
                        modifier = Modifier.animateItem(),
                        text = relativeDateText(item.date),
                    )
                }
            }
            is UpdatesUiModel.Anime -> eu.kanade.presentation.tsuzuki.updates.TsuzukiAnimeUpdateEntry(
                item.item,
                Modifier.animateItem(),
                animeSelection,
            )
            is UpdatesUiModel.Item -> {
                val updatesItem = item.item
                UpdatesUiItem(
                    modifier = Modifier.animateItem(),
                    update = updatesItem.update,
                    selected = updatesItem.selected,
                    readProgress = updatesItem.update.lastPageRead
                        .takeIf { !updatesItem.update.read && it > 0L }
                        ?.let {
                            if (updatesItem.isNovel) {
                                // For novels, lastPageRead stores progress percentage (0-100)
                                stringResource(
                                    TDMR.strings.chapter_progress_novel,
                                    it.toInt(),
                                )
                            } else {
                                stringResource(
                                    MR.strings.chapter_progress,
                                    it + 1,
                                )
                            }
                        },
                    onLongClick = {
                        onUpdateSelected(updatesItem, !updatesItem.selected, true)
                    },
                    onClick = {
                        when {
                            selectionMode -> onUpdateSelected(updatesItem, !updatesItem.selected, false)
                            else -> onClickUpdate(updatesItem)
                        }
                    },
                    onClickCover = { onClickCover(updatesItem) }.takeIf { !selectionMode },
                    onDownloadChapter = { action: ChapterDownloadAction ->
                        onDownloadChapter(listOf(updatesItem), action)
                    }.takeIf { !selectionMode },
                    downloadStateProvider = updatesItem.downloadStateProvider,
                    downloadProgressProvider = updatesItem.downloadProgressProvider,
                )
            }
        }
    }
}

@Composable
private fun UpdatesUiItem(
    update: UpdatesWithRelations,
    selected: Boolean,
    readProgress: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickCover: (() -> Unit)?,
    onDownloadChapter: ((ChapterDownloadAction) -> Unit)?,
    // Download Indicator
    downloadStateProvider: () -> Download.State,
    downloadProgressProvider: () -> Int,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    // Tsuzuki themes: each update is a tile (design board "Updates").
    val tsuzuki = eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens
    val themed = tsuzuki.style != eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
    val mutedText = when {
        !themed -> LocalContentColor.current.copy(alpha = DISABLED_ALPHA)
        selected -> tsuzuki.dotOn
        else -> tsuzuki.mutedText
    }
    val tileShape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .then(
                if (tsuzuki.style != eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE) {
                    Modifier
                        .padding(horizontal = 12.dp, vertical = 3.dp)
                        .clip(tileShape)
                        .background(tsuzuki.tile)
                        .then(
                            tsuzuki.tileBorder?.let { Modifier.border(1.dp, it, tileShape) } ?: Modifier,
                        )
                } else {
                    Modifier
                },
            )
            .selectedBackground(selected)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    onLongClick()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            )
            .height(56.dp)
            .padding(horizontal = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Square(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .fillMaxHeight(),
            data = update.coverData,
            contentDescription = update.mangaTitle,
            onClick = onClickCover,
        )

        Column(
            modifier = Modifier
                .padding(horizontal = MaterialTheme.padding.medium)
                .weight(1f),
        ) {
            Text(
                text = if (tsuzuki.isDot) update.mangaTitle.uppercase() else update.mangaTitle,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
                color = if (update.read) mutedText else LocalContentColor.current,
                overflow = TextOverflow.Ellipsis,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                var textHeight by remember { mutableIntStateOf(0) }
                if (!update.read) {
                    Icon(
                        imageVector = Icons.Filled.Circle,
                        contentDescription = stringResource(MR.strings.unread),
                        modifier = Modifier
                            .height(8.dp)
                            .padding(end = 4.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (update.bookmark) {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = stringResource(MR.strings.action_filter_bookmarked),
                        modifier = Modifier
                            .sizeIn(maxHeight = with(LocalDensity.current) { textHeight.toDp() - 2.dp }),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Text(
                    text = update.shownChapterName().let { if (tsuzuki.isDot) it.uppercase() else it },
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (update.read) mutedText else LocalContentColor.current,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { textHeight = it.size.height },
                    modifier = Modifier
                        .weight(weight = 1f, fill = false),
                )
                if (readProgress != null) {
                    DotSeparatorText()
                    Text(
                        text = if (tsuzuki.isDot) readProgress.uppercase() else readProgress,
                        maxLines = 1,
                        color = mutedText,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        ChapterDownloadIndicator(
            enabled = onDownloadChapter != null,
            modifier = Modifier.padding(start = 4.dp),
            downloadStateProvider = downloadStateProvider,
            downloadProgressProvider = downloadProgressProvider,
            onClick = { onDownloadChapter?.invoke(it) },
        )
    }
}

/**
 * Composable for showing updates grouped by novel.
 * Shows novel title with count of new chapters.
 */
internal fun LazyListScope.updatesNovelGroups(
    groups: List<UpdatesNovelGroup>,
    onClickGroup: (Long) -> Unit,
) {
    items(
        items = groups,
        key = { "novel-group-${it.mangaId}" },
    ) { group ->
        UpdatesNovelGroupItem(
            group = group,
            onClick = { onClickGroup(group.mangaId) },
        )
    }
}

@Composable
private fun UpdatesNovelGroupItem(
    group: UpdatesNovelGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens.style !=
        eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
    ) {
        eu.kanade.presentation.tsuzuki.novel.TsuzukiUpdatesGroupTile(group, onClick, modifier)
        return
    }
    Row(
        modifier = modifier
            .combinedClickable(onClick = onClick)
            .height(56.dp)
            .padding(horizontal = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Square(
            modifier = Modifier
                .padding(vertical = 6.dp)
                .fillMaxHeight(),
            data = group.coverUrl,
        )
        Column(
            modifier = Modifier
                .padding(horizontal = MaterialTheme.padding.medium)
                .weight(1f),
        ) {
            Text(
                text = group.mangaTitle,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (group.hasUnreadChapters) {
                    Icon(
                        imageVector = Icons.Filled.Circle,
                        contentDescription = null,
                        modifier = Modifier
                            .height(8.dp)
                            .padding(end = 4.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = "${group.chapterCount} new chapter${if (group.chapterCount > 1) "s" else ""}",
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = if (group.hasUnreadChapters) 1f else DISABLED_ALPHA),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
