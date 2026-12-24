package eu.kanade.tachiyomi.tsuzuki.update

import eu.kanade.tachiyomi.extension.model.Extension

/**
 * The stores a refresh of only novels ([isNovel]) or only manga can leave alone: what is known of them is all of the
 * other type. A store nothing is known of, or that has both, is always asked.
 */
internal fun storesOfOtherType(known: Collection<Extension.Available>, isNovel: Boolean): Set<String> =
    known.groupBy { it.store.indexUrl }.filterValues { listed -> listed.none { it.isNovel == isNovel } }.keys

/** Keep cached entries for stores that were skipped or failed to answer. */
internal fun extensionsAfterRefresh(
    known: Collection<Extension.Available>,
    fetched: List<Extension.Available>,
    skipped: Set<String>,
    disabled: Set<String>,
    failed: Set<String>,
): List<Extension.Available> {
    val retainedStores = (skipped + failed) - disabled
    return known.filter { it.store.indexUrl in retainedStores } + fetched
}
