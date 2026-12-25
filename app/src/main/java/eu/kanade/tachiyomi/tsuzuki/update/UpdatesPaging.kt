package eu.kanade.tachiyomi.tsuzuki.update

/** Books to have before a list grouped by book stops loading by itself. */
private const val GROUPED_TARGET = 30

/** Rows that fill a tablet, so that scrolling can ask for more. */
private const val ROWS_TARGET = 25

/**
 * Whether the database holds more rows to show: the last page was full and its oldest row, fetched at [oldestFetch],
 * is newer than the moment the list was cleared.
 */
internal fun hasMoreUpdates(loaded: Int, limit: Long, oldestFetch: Long?, clearedAt: Long): Boolean =
    loaded >= limit && oldestFetch != null && oldestFetch > clearedAt

/**
 * Whether to load the next page without waiting for a scroll. Manga, Novels and Downloaded are filtered after a page is
 * read, so a page can leave few rows or none, and a list that doesn't scroll never asks for more. [bookIds] holds the
 * book of each row shown.
 */
internal fun needsNextUpdatesPage(bookIds: List<Long>, grouped: Boolean, hasMore: Boolean): Boolean =
    hasMore && if (grouped) bookIds.distinct().size < GROUPED_TARGET else bookIds.size < ROWS_TARGET
