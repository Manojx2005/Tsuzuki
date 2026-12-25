package eu.kanade.tachiyomi.tsuzuki.migration

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate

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

/**
 * Collects the database changes of books whose files are already moved and writes them [chunkSize] at a time. They
 * have to be written even when the job is cancelled, or those books no longer find their downloads.
 */
internal class PendingSourceChanges(
    private val chunkSize: Int,
    private val write: suspend (List<MangaUpdate>) -> Unit,
) {
    private val pending = mutableListOf<MangaUpdate>()

    suspend fun add(change: MangaUpdate) {
        pending += change
        if (pending.size >= chunkSize) flush()
    }

    suspend fun flush() {
        if (pending.isEmpty()) return
        val chunk = pending.toList()
        pending.clear()
        withContext(NonCancellable) { write(chunk) }
    }
}
