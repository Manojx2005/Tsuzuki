package eu.kanade.presentation.tsuzuki.more

/** Everything More leads to, in the order of the approved board (docs/design/boards/easier-2026-12, "Main"). */
internal enum class MoreTile(val isSwitch: Boolean = false) {
    DOWNLOADED_ONLY(isSwitch = true),
    INCOGNITO(isSwitch = true),
    SETTINGS,
    HISTORY,
    DOWNLOAD_QUEUE,
    STATISTICS,
    CATEGORIES,
    DATA_AND_STORAGE,
    HELP,
    ABOUT,

    /** Only while anime is off: one full-width row at the end that leads to the switch. */
    ANIME,
}

/** [flat] puts the icon beside the name, for screens too low for tiles. */
internal data class MoreLayout(val columns: Int, val flat: Boolean) {

    /** Two switches share the first row, whatever the number of columns. */
    fun span(tile: MoreTile): Int = when {
        tile == MoreTile.ANIME -> columns
        tile.isSwitch && columns == WIDE_COLUMNS -> 2
        else -> 1
    }

    fun isFlat(tile: MoreTile): Boolean = flat || tile == MoreTile.ANIME || span(tile) == 2
}

private const val WIDE_COLUMNS = 4
private const val WIDE_CONTENT_DP = 740
private const val LOW_SCREEN_DP = 480

/** [contentWidth] is what is left beside the rail and the page margins, in dp. */
internal fun moreLayout(contentWidth: Int, screenHeight: Int, fontScale: Float): MoreLayout {
    val low = screenHeight < LOW_SCREEN_DP
    val columns = when {
        fontScale >= 1.5f && contentWidth < 600 -> 1
        contentWidth >= WIDE_CONTENT_DP || (low && contentWidth >= 600) -> WIDE_COLUMNS
        else -> 2
    }
    return MoreLayout(columns = columns, flat = low)
}

/** The tiles row by row; a row's spans add up to the number of columns, except that the last one may be short. */
internal fun moreRows(layout: MoreLayout, showAnime: Boolean): List<List<MoreTile>> {
    val rows = mutableListOf<MutableList<MoreTile>>()
    var free = 0
    MoreTile.entries.filter { it != MoreTile.ANIME || showAnime }.forEach { tile ->
        val span = layout.span(tile)
        if (span > free) {
            rows += mutableListOf<MoreTile>()
            free = layout.columns
        }
        rows.last() += tile
        free -= span
    }
    return rows
}

/** The only number on More: what is waiting to download. Nothing says zero. */
internal fun moreQueueNumber(pending: Int): String? = pending.takeIf { it > 0 }?.toString()
