package eu.kanade.presentation.tsuzuki.history

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.TsuzukiProgressBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.tileFill
import eu.kanade.presentation.theme.tsuzuki.tsuzukiSelectedTile
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.util.lang.toTimestampString
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter

/**
 * History row in the Tsuzuki themes (design board "History"): a tile with the cover,
 * title, "chapter · time", a progress bar for the chapter, and a remove button.
 */
@Composable
fun TsuzukiHistoryItem(
    history: HistoryWithRelations,
    onClickCover: () -> Unit,
    onClickResume: () -> Unit,
    onClickDelete: () -> Unit,
    onClickFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    timeFormatter: DateTimeFormatter,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    // Novels store scroll progress as a percent; manga store a page index we can't turn into a
    // fraction here, so they only show a full bar once read.
    val progress: Float? = when {
        history.chapterRead -> 1f
        history.isNovel && history.lastPageRead > 0 -> (history.lastPageRead / 100f).coerceIn(0f, 1f)
        else -> null
    }
    val readAt = remember(history.readAt, timeFormatter) {
        history.readAt?.toTimestampString(timeFormatter).orEmpty()
    }
    val chapter = if (history.chapterNumber > -1) {
        stringResource(MR.strings.tsz_reader_chapter_position, formatChapterNumber(history.chapterNumber))
    } else {
        null
    }

    TsuzukiHistoryRow(
        title = history.title,
        detail = listOfNotNull(chapter, readAt.takeIf { it.isNotEmpty() }).joinToString(" · "),
        cover = history.coverData,
        progress = progress,
        onClick = onClickResume,
        onClickCover = onClickCover,
        onClickRemove = onClickDelete,
        modifier = modifier,
        isSelected = isSelected,
        selectionMode = selectionMode,
        onLongClick = onLongClick,
    ) {
        if (!selectionMode && !history.coverData.isMangaFavorite) {
            IconButton(onClick = onClickFavorite) {
                Icon(
                    Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(MR.strings.add_to_library),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** The tile of a read chapter or a watched episode. [action] stands before the remove button. */
@Composable
internal fun TsuzukiHistoryRow(
    title: String,
    detail: String,
    cover: Any?,
    progress: Float?,
    onClick: () -> Unit,
    onClickCover: () -> Unit,
    onClickRemove: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
) {
    val t = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(18.dp)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .fillMaxWidth()
            .clip(shape)
            .then(tileFill(t, shape))
            .tsuzukiSelectedTile(isSelected, shape)
            .semantics { if (selectionMode) selected = isSelected }
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MangaCover.Book(
            data = cover,
            contentDescription = if (selectionMode) "" else title,
            modifier = Modifier.width(44.dp),
            shape = RoundedCornerShape(6.dp),
            onClick = if (selectionMode) null else onClickCover,
            generatedTitle = title,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = t.case(title),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = t.case(detail),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            progress?.let { TsuzukiProgressBar(it, dots = 16, thickness = 4.dp) }
        }
        action()
        if (isSelected) {
            Icon(Icons.Outlined.Check, null, Modifier.padding(horizontal = 12.dp), tint = t.accent)
        } else if (!selectionMode) {
            IconButton(onClick = onClickRemove) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(MR.strings.action_delete),
                    tint = muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
