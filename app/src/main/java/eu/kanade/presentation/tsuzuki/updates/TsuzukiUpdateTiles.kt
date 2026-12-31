package eu.kanade.presentation.tsuzuki.updates

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.fadedWhile
import eu.kanade.presentation.theme.tsuzuki.tileFill
import eu.kanade.presentation.theme.tsuzuki.tsuzukiPress
import eu.kanade.presentation.theme.tsuzuki.tsuzukiSelectedTile
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

// Board "Updates": the tiles of new chapters and new episodes. Novels, manga and anime all use these.

/** One new chapter or episode on the phone: square cover, title, name with its state, and [trailing] (download). */
@Composable
internal fun TsuzukiUpdateTile(
    title: String,
    name: String,
    cover: Any?,
    /** Read or watched. */
    done: Boolean,
    bookmark: Boolean,
    progress: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onClickCover: (() -> Unit)?,
    newLabel: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    val t = TsuzukiTheme.tokens
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(18.dp)
    val muted = if (selected) t.dotOn else t.mutedText
    val main = if (done) muted else t.dotOn
    Row(
        modifier
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(shape)
            .then(tileFill(t, shape))
            .tsuzukiSelectedTile(selected, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let {
                    {
                        it()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
            )
            .semantics { this.selected = selected }
            .height(56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Square(
            data = cover,
            modifier = Modifier.padding(vertical = 6.dp).fillMaxHeight(),
            contentDescription = title,
            onClick = onClickCover,
            generatedTitle = title,
        )
        Column(Modifier.padding(horizontal = 16.dp).weight(1f)) {
            Text(
                t.case(title),
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
                color = main,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!done) {
                    Box(
                        Modifier
                            .padding(end = 4.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(t.accent)
                            .semantics { contentDescription = newLabel },
                    )
                }
                if (bookmark) {
                    Icon(
                        Icons.Filled.Bookmark,
                        contentDescription = stringResource(MR.strings.action_filter_bookmarked),
                        modifier = Modifier.padding(end = 2.dp).size(14.dp),
                        tint = t.accent,
                    )
                }
                Text(
                    t.case(name),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = main,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (progress != null) {
                    Text(
                        t.case(" • $progress"),
                        maxLines = 1,
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
            }
        }
        trailing()
    }
}

/** The new chapters or episodes of one title: cover, title, "N new · latest", and NEW or SAVED. */
@Composable
internal fun TsuzukiUpdateGroupTile(
    title: String,
    subtitle: String,
    cover: Any?,
    hasNew: Boolean,
    saved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(22.dp)
    val press = remember { MutableInteractionSource() }
    Row(
        modifier
            .tsuzukiPress(press)
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(shape)
            .then(tileFill(t, shape))
            .clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UpdateCoverAndText(title, subtitle, cover, Modifier.weight(1f))
        when {
            hasNew -> UpdateStatusPill(t.case(stringResource(MR.strings.tsz_updates_new)), filled = true)
            saved -> UpdateStatusPill(t.case(stringResource(MR.strings.tsz_updates_saved)), filled = false)
        }
    }
}

/** A row of the tablet list (board "TabletUpdates"), for a chapter, an episode or a group. */
@Composable
internal fun TsuzukiUpdateListRow(
    title: String,
    subtitle: String,
    cover: Any?,
    /** Read or watched. */
    done: Boolean,
    doneLabel: String,
    saved: Boolean,
    /** Shown in the preview pane. */
    highlighted: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val t = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(22.dp)
    val press = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Row(
        modifier
            .tsuzukiPress(press)
            .padding(vertical = 3.dp)
            .fillMaxWidth()
            .clip(shape)
            .then(tileFill(t, shape))
            .then(if (highlighted) Modifier.border(2.dp, t.accent, shape) else Modifier)
            .tsuzukiSelectedTile(selected, shape)
            .combinedClickable(
                interactionSource = press,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick?.let {
                    {
                        it()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
            )
            .semantics { this.selected = selected }
            .padding(10.dp)
            .fadedWhile(done && !saved, 0.55f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UpdateCoverAndText(title, subtitle, cover, Modifier.weight(1f))
        when {
            !done -> UpdateStatusPill(t.case(stringResource(MR.strings.tsz_updates_new)), filled = true)
            saved -> UpdateStatusPill(t.case(stringResource(MR.strings.tsz_updates_saved)), filled = false)
            else -> Text(
                t.case(doneLabel),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun UpdateCoverAndText(title: String, subtitle: String, cover: Any?, modifier: Modifier) {
    val t = TsuzukiTheme.tokens
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        MangaCover.Book(data = cover, generatedTitle = title, modifier = Modifier.width(44.dp).height(62.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                t.case(title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                t.case(subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** NEW on the accent, SAVED as an outline. */
@Composable
private fun UpdateStatusPill(text: String, filled: Boolean) {
    val t = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.clip(shape)
            .then(
                if (filled) {
                    Modifier.background(t.accent)
                } else {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface, shape)
                },
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (filled) t.onAccent else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Another new chapter or episode of the title in the preview pane. */
@Composable
internal fun OtherUpdateRow(name: String, done: Boolean, onClick: () -> Unit) {
    val t = TsuzukiTheme.tokens
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            t.case(name),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (done) 0.55f else 1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!done) {
            Box(Modifier.padding(start = 8.dp).size(8.dp).clip(CircleShape).background(t.accent))
        }
    }
}
