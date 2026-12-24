package eu.kanade.tachiyomi.tsuzuki.update

import eu.kanade.tachiyomi.extension.model.Extension

/**
 * The stores a refresh of only novels ([isNovel]) or only manga can leave alone: what is known of them is all of the
 * other type. A store nothing is known of, or that has both, is always asked.
 */
internal fun storesOfOtherType(known: Collection<Extension.Available>, isNovel: Boolean): Set<String> =
    known.groupBy { it.store.indexUrl }.filterValues { listed -> listed.none { it.isNovel == isNovel } }.keys

/**
 * The available extensions after a refresh that left [skipped] alone. What those stores had stays, because an
 * installed extension that is missing from the list counts as obsolete. When none of the asked stores answered,
 * everything known stays for the same reason.
 */
internal fun extensionsAfterRefresh(
    known: Collection<Extension.Available>,
    fetched: List<Extension.Available>,
    skipped: Set<String>,
    disabled: Set<String>,
): List<Extension.Available> {
    if (skipped.isEmpty()) return fetched
    return known.filter { it.store.indexUrl !in disabled && (fetched.isEmpty() || it.store.indexUrl in skipped) } +
        fetched
}
