package eu.kanade.tachiyomi.tsuzuki.migration

import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.CatalogueSource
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

/**
 * The chapters waiting to be downloaded of books that move to another source. Moving the files of a book takes them
 * out of the queue; the ids of its chapters stay, so they can wait again once it is clear where the book is.
 */
internal class WaitingDownloads(
    private val queue: () -> List<Download>,
    private val putBack: (List<Download>) -> Unit,
) {
    private val waiting = mutableMapOf<Long, List<Download>>()

    /** Remembers what waits for the book. Call before its files move. */
    fun remember(mangaId: Long) {
        val downloads = queue().filter { it.mangaId == mangaId }
        if (downloads.isNotEmpty()) waiting[mangaId] = downloads
    }

    /** The books are of [source] now. Without a source that can download, their chapters are left out. */
    fun moved(mangaIds: List<Long>, source: CatalogueSource?) {
        val downloads = mangaIds.flatMap { waiting.remove(it).orEmpty() }.filter { it.isUnfinished() }
        if (source != null && downloads.isNotEmpty()) putBack(downloads.map { it.copy(source = source) })
    }

    /** The books that were not reported as moved stay at their source. */
    fun restoreRest() {
        val downloads = waiting.values.flatten().filter { it.isUnfinished() }.map { it.copy() }
        waiting.clear()
        if (downloads.isNotEmpty()) putBack(downloads)
    }

    // One that was being downloaded can still finish before its book moves
    private fun Download.isUnfinished() = status != Download.State.DOWNLOADED
}
