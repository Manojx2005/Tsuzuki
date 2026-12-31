package eu.kanade.presentation.tsuzuki.download

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/** Rows a series shows before "+N more": a novel can queue hundreds of chapters. */
internal const val QUEUE_GROUP_ROWS = 5

/** What a row shows right now. [details] is the full error text to copy. */
internal data class QueueRowState(
    val progress: Float,
    val label: String,
    val failed: Boolean = false,
    val details: String? = null,
)

/** One chapter or episode. [state] is read inside the row, so progress redraws only that row. */
internal class QueueRow(
    val id: Long,
    val title: String,
    val state: @Composable () -> QueueRowState,
    /** Null when it can't be taken off the list now. */
    val onRemove: (() -> Unit)?,
    /** Already on the device: removing it deletes the file. */
    val saved: Boolean = false,
    val movable: Boolean = false,
    /** Running or failed: stays in sight while the series is folded. */
    val important: Boolean = false,
    val onRetry: (() -> Unit)? = null,
)

internal class QueueAction(
    val label: String,
    val icon: ImageVector? = null,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

/** The queued chapters or episodes of one series from one source. */
internal class QueueGroup(
    val key: String,
    val title: String,
    val source: String?,
    val rows: List<QueueRow>,
    val summary: String? = null,
    val actions: List<QueueAction> = emptyList(),
    /** Takes the new order of some of the group's rows; the queue's other entries keep their places. */
    val onReorder: ((List<Long>) -> Unit)? = null,
    val onMove: ((id: Long, top: Boolean) -> Unit)? = null,
)

/** The rows of a folded group, in list order: running and failed ones first of all, then the next in line. */
internal fun <T> foldedRows(rows: List<T>, limit: Int = QUEUE_GROUP_ROWS, important: (T) -> Boolean): List<T> {
    if (rows.size <= limit) return rows
    val kept = rows.indices.filter { important(rows[it]) }.take(limit).toMutableSet()
    for (index in rows.indices) {
        if (kept.size == limit) break
        kept += index
    }
    return rows.filterIndexed { index, _ -> index in kept }
}

/** [rows] in the order of a drag that is still going on; rows the drag didn't know stay at the end. */
internal fun <T> draggedRows(rows: List<T>, order: List<Long>?, id: (T) -> Long): List<T> {
    if (order == null) return rows
    val places = order.withIndex().associate { (index, value) -> value to index }
    return rows.sortedBy { places[id(it)] ?: Int.MAX_VALUE }
}
