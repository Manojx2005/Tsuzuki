package eu.kanade.tachiyomi.tsuzuki.migration

import tachiyomi.domain.manga.model.Manga

internal data class QuickMigrationSelection(val waiting: List<Manga>, val moved: List<Manga>)

/**
 * Android can stop a quick migration halfway and run it again with the same books. The ones already [moved] must not
 * be looked at again: they are found in the target source, so they would count as books that source already had, and
 * with "remove skipped" they would be taken out of the library.
 */
internal fun splitQuickMigration(selected: List<Manga>, sourceId: Long, targetSourceId: Long) = QuickMigrationSelection(
    waiting = selected.filter { it.source == sourceId && it.favorite },
    moved = selected.filter { it.source == targetSourceId && it.favorite },
)
