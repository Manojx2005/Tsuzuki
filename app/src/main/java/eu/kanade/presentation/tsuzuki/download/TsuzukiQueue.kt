package eu.kanade.presentation.tsuzuki.download

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuItem
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiProgressBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.tsuzuki.browse.tsuzukiGroupedTile
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.error.redactErrorText
import eu.kanade.tachiyomi.util.system.copyToClipboard
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.ui.res.stringResource as androidStringResource

/**
 * The one download list for novels, manga, anime and translations (board 07-system "Downloads"): a
 * "TITLE · SOURCE" label per series, then a row per chapter or episode with a drag handle, dotted progress, its
 * status and ✕. A tap on a row opens its menu, so nothing needs dragging.
 */
@Composable
internal fun TsuzukiQueueList(
    groups: List<QueueGroup>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onRetryFailed: (() -> Unit)? = null,
    onClearFailed: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val order = groups.map { group -> group.key to group.rows.map(QueueRow::id) }
    val currentGroups by rememberUpdatedState(groups)
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    // The group and row order of a drag. It stays until the queue has taken it over, so rows never jump back.
    var dragged by remember { mutableStateOf<Pair<String, List<Long>>?>(null) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(order) { if (!dragging) dragged = null }

    fun visibleRows(group: QueueGroup): List<QueueRow> {
        val rows = draggedRows(group.rows, dragged?.takeIf { it.first == group.key }?.second, QueueRow::id)
        return if (group.key in expanded) rows else foldedRows(rows, important = QueueRow::important)
    }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val movingId = from.key as? Long ?: return@rememberReorderableLazyListState
        val targetId = to.key as? Long ?: return@rememberReorderableLazyListState
        val group = currentGroups.firstOrNull { group -> group.rows.any { it.id == movingId } }
            ?: return@rememberReorderableLazyListState
        val rows = visibleRows(group)
        val oldIndex = rows.indexOfFirst { it.id == movingId }
        val newIndex = rows.indexOfFirst { it.id == targetId && it.movable }
        if (oldIndex < 0 || newIndex < 0 || oldIndex == newIndex) return@rememberReorderableLazyListState
        dragged = group.key to rows.map(QueueRow::id).toMutableList().apply { add(newIndex, removeAt(oldIndex)) }
    }
    val layoutDirection = LocalLayoutDirection.current
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            end = contentPadding.calculateEndPadding(layoutDirection),
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
    ) {
        if (header != null) item(key = "header") { header() }
        if (onRetryFailed != null && onClearFailed != null) {
            item(key = "failed") { FailedActions(onRetryFailed, onClearFailed) }
        }
        groups.forEach { group ->
            item(key = "group-${group.key}", contentType = "group") { QueueGroupHeader(group) }
            val rows = visibleRows(group)
            val hidden = group.rows.size - rows.size
            val canFold = group.key in expanded && group.rows.size > QUEUE_GROUP_ROWS
            val hasFooter = hidden > 0 || canFold
            val canMove = group.onReorder != null && group.rows.count(QueueRow::movable) > 1
            itemsIndexed(rows, key = { _, row -> row.id }, contentType = { _, _ -> "row" }) { index, row ->
                ReorderableItem(reorderState, key = row.id) { isDragging ->
                    val handle = if (canMove && row.movable) {
                        Modifier.draggableHandle(
                            onDragStarted = { dragging = true },
                            onDragStopped = {
                                dragging = false
                                val ids = dragged?.second
                                val now = currentGroups.firstOrNull { it.key == group.key }
                                if (ids == null || now?.onReorder == null) {
                                    dragged = null
                                } else {
                                    now.onReorder.invoke(
                                        ids.filter { id ->
                                            now.rows.any { it.id == id && it.movable }
                                        },
                                    )
                                }
                            },
                        )
                    } else {
                        null
                    }
                    QueueRowItem(
                        row = row,
                        handle = handle,
                        onMove = group.onMove?.takeIf { canMove && row.movable },
                        // Tiles are see-through in Colour, so a dragged row gets the page behind it.
                        modifier = Modifier
                            .then(
                                if (isDragging) {
                                    Modifier.background(MaterialTheme.colorScheme.background)
                                } else {
                                    Modifier
                                },
                            )
                            .then(
                                tsuzukiGroupedTile(first = index == 0, last = index == rows.lastIndex && !hasFooter),
                            ),
                    )
                }
            }
            if (hasFooter) {
                item(key = "more-${group.key}", contentType = "more") {
                    QueueMoreRow(hidden) {
                        expanded = if (group.key in expanded) expanded - group.key else expanded + group.key
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FailedActions(onRetry: () -> Unit, onClear: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TsuzukiPill(
            text = androidStringResource(R.string.tsz_anime_retry_failed),
            selected = false,
            onClick = onRetry,
            role = Role.Button,
        )
        TsuzukiPill(
            text = androidStringResource(R.string.tsz_anime_clear_failed),
            selected = false,
            onClick = onClear,
            role = Role.Button,
        )
    }
}

@Composable
private fun QueueGroupHeader(group: QueueGroup) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(bottom = 4.dp)) {
            TsuzukiSectionLabel(
                text = listOfNotNull(group.title, group.source).joinToString(" · "),
                contentPadding = PaddingValues(0.dp),
            )
            if (group.summary != null) {
                Text(
                    TsuzukiTheme.tokens.case(group.summary),
                    color = TsuzukiTheme.tokens.mutedText,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        if (group.actions.isNotEmpty()) {
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        stringResource(MR.strings.label_more),
                        tint = TsuzukiTheme.tokens.mutedText,
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    group.actions.forEach { action ->
                        TsuzukiMenuItem(
                            text = action.label,
                            icon = action.icon,
                            danger = action.danger,
                            onClick = {
                                menu = false
                                action.onClick()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueRowItem(
    row: QueueRow,
    handle: Modifier?,
    onMove: ((Long, Boolean) -> Unit)?,
    modifier: Modifier,
) {
    val tokens = TsuzukiTheme.tokens
    val context = LocalContext.current
    val state = row.state()
    val errorLabel = stringResource(MR.strings.download_notifier_title_error)
    val removeLabel = stringResource(if (row.saved) MR.strings.action_delete else MR.strings.action_cancel)
    val onRetry = row.onRetry?.takeIf { state.failed }
    var menu by remember { mutableStateOf(false) }
    val menuActions = buildList {
        if (onMove != null) {
            add(QueueAction(stringResource(MR.strings.action_move_to_top)) { onMove(row.id, true) })
            add(QueueAction(stringResource(MR.strings.action_move_to_bottom)) { onMove(row.id, false) })
        }
        if (onRetry != null) {
            add(QueueAction(stringResource(MR.strings.action_retry), TsuzukiMenuIcons.refresh, onClick = onRetry))
        }
        if (state.details != null) {
            add(
                QueueAction(stringResource(TDMR.strings.novel_downloads_copy_error), TsuzukiMenuIcons.duplicates) {
                    context.copyToClipboard(errorLabel, redactErrorText(state.details))
                },
            )
        }
        if (row.onRemove != null) {
            add(QueueAction(removeLabel, TsuzukiMenuIcons.cancel, danger = true, onClick = row.onRemove))
        }
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (handle != null) {
            Box(handle.size(40.dp, 56.dp), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.DragIndicator,
                    stringResource(MR.strings.tsz_quotes_drag_to_reorder),
                    Modifier.size(20.dp),
                    tint = tokens.mutedText,
                )
            }
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Box(Modifier.weight(1f)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        enabled = menuActions.isNotEmpty(),
                        onClickLabel = stringResource(MR.strings.label_more),
                        role = Role.Button,
                    ) { menu = true }
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    tokens.case(row.title),
                    color = tokens.dotOn,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TsuzukiProgressBar(progress = state.progress, dots = 14, thickness = 4.dp)
                Text(
                    tokens.case(state.label),
                    color = if (state.failed) tokens.accent else tokens.mutedText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                menuActions.forEach { action ->
                    TsuzukiMenuItem(
                        text = action.label,
                        icon = action.icon,
                        danger = action.danger,
                        onClick = {
                            menu = false
                            action.onClick()
                        },
                    )
                }
            }
        }
        if (onRetry != null) {
            IconButton(onClick = onRetry) {
                Icon(Icons.Outlined.Refresh, stringResource(MR.strings.action_retry), tint = tokens.accent)
            }
        }
        if (row.onRemove != null) {
            IconButton(onClick = row.onRemove) {
                Icon(
                    if (row.saved) Icons.Outlined.DeleteOutline else Icons.Outlined.Close,
                    removeLabel,
                    Modifier.size(20.dp),
                    tint = tokens.dotOn,
                )
            }
        } else {
            Spacer(Modifier.width(16.dp))
        }
    }
}

@Composable
private fun QueueMoreRow(hidden: Int, onClick: () -> Unit) {
    val tokens = TsuzukiTheme.tokens
    val label = if (hidden > 0) {
        stringResource(TDMR.strings.novel_downloads_more_errors, hidden)
    } else {
        stringResource(TDMR.strings.novel_downloads_show_less)
    }
    Box(
        tsuzukiGroupedTile(first = false, last = true)
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(tokens.case(label), color = tokens.mutedText, style = MaterialTheme.typography.labelLarge)
    }
}
