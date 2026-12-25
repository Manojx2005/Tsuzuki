package eu.kanade.tachiyomi.tsuzuki.library

import tachiyomi.domain.manga.model.MangaWithChapterCount

/** The most read copy, then the one with the most chapters. */
internal val bestCopy: Comparator<MangaWithChapterCount> =
    compareBy<MangaWithChapterCount> { it.readCount }.thenBy { it.chapterCount }

/**
 * The books of [selected] that have to stay, so that every group of duplicates keeps at least one copy: the [best] one
 * of each group that is selected whole. A book can be in several groups, and one that stays counts for all of them.
 */
internal fun <T> copiesToKeep(groups: Iterable<List<T>>, selected: Set<T>, best: Comparator<in T>): Set<T> {
    val kept = mutableSetOf<T>()
    groups.forEach { group ->
        if (group.isNotEmpty() && group.all { it in selected && it !in kept }) kept += group.maxWith(best)
    }
    return kept
}

/**
 * [copiesToKeep] for books by id. [load] reads them as they are now: a removal that waited for another one must not
 * count copies that are already gone. [counts] is false for books the current filter doesn't see as copies. A book in
 * none of the [groups] stays too: after a scan that failed, nothing says that there is another copy of it.
 */
internal suspend fun copiesToKeepNow(
    groups: Collection<List<Long>>,
    selected: Set<Long>,
    load: suspend (List<Long>) -> List<MangaWithChapterCount>,
    counts: (MangaWithChapterCount) -> Boolean,
): Set<Long> {
    val touched = groups.filter { group -> group.any { it in selected } }
    val copies = load(touched.flatten().distinct())
        .filter { it.manga.favorite && counts(it) }
        .associateBy { it.manga.id }
    val best = compareBy(bestCopy) { id: Long -> copies.getValue(id) }
    val kept = copiesToKeep(touched.map { group -> group.filter { it in copies } }, selected, best)
    return kept + (selected - touched.flatten().toSet())
}
