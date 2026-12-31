package eu.kanade.tachiyomi.tsuzuki.download

import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.download.Downloader.Companion.TMP_DIR_SUFFIX
import eu.kanade.tachiyomi.data.download.model.Download
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * A chapter is saved in a folder ending in `_tmp` until it is complete. The folder stays while the chapter waits, is
 * paused or failed, so it goes on where it was. When the reader cancels the chapter, nothing uses it again.
 */
internal class UnfinishedDownloads(
    private val queue: () -> List<Download>,
    private val findMangaDir: (Download, title: String) -> UniFile?,
    private val chapterDirName: (DownloadNames) -> String,
    private val currentNames: suspend (Download) -> DownloadNames,
) {

    // Looking whether a chapter is queued again and deleting its folder must not mix with starting that chapter
    private val lock = Mutex()

    suspend fun createFolder(mangaDir: UniFile, chapterDirName: String): UniFile = lock.withLock {
        mangaDir.createDirectory(chapterDirName + TMP_DIR_SUFFIX)!!
    }

    /**
     * Whether the chapter is already complete in storage. That happens when Android stops the app after the chapter got
     * its real name and before the queue knew: loading it again would save a second copy next to it.
     */
    fun isFinished(mangaDir: UniFile, chapterDirName: String): Boolean {
        val folder = mangaDir.findFile(chapterDirName)
        val finished = when {
            listOf(".cbz", ".zip").any { mangaDir.findFile(chapterDirName + it) != null } -> true
            folder == null -> false
            // An empty folder is no chapter, and it would keep the finished one from getting its name
            folder.listFiles()?.isEmpty() == true -> {
                folder.delete()
                false
            }
            else -> true
        }
        if (finished) unfinishedNames(chapterDirName).forEach { mangaDir.findFile(it)?.delete() }
        return finished
    }

    /** Deletes what was saved of the [canceled] chapters, once the [stopping] job no longer writes pages. */
    suspend fun delete(canceled: List<Download>, stopping: Job?) {
        stopping?.join()
        canceled.groupBy { it.mangaId to it.source.id }.values.forEach { ofBook ->
            try {
                deleteOfBook(ofBook)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logcat(LogPriority.ERROR, e) { "Could not delete the unfinished chapters of a book" }
            }
        }
    }

    private suspend fun deleteOfBook(canceled: List<Download>) {
        // The book can have been renamed since the chapter was queued
        val titles = setOf(canceled.first().mangaTitle, currentNames(canceled.first()).mangaTitle)
        titles.mapNotNull { findMangaDir(canceled.first(), it) }.forEach { mangaDir ->
            val unfinished = mangaDir.listFiles().orEmpty().filter { it.name?.endsWith(TMP_DIR_SUFFIX) == true }
            if (unfinished.isEmpty()) return@forEach
            canceled.forEach { download -> deleteOfChapter(download, unfinished) }
        }
    }

    private suspend fun deleteOfChapter(download: Download, unfinished: List<UniFile>) {
        val names = setOf(download.currentNames(null, null), currentNames(download)).map(chapterDirName)
        val files = unfinished.filter { file -> names.any { file.name in unfinishedNames(it) } }
        if (files.isEmpty()) return
        lock.withLock {
            if (queue().any { it.chapterId == download.chapterId }) return
            files.forEach { it.delete() }
        }
    }

    private fun unfinishedNames(chapterDirName: String) =
        listOf("", ".cbz", ".zip").map { chapterDirName + it + TMP_DIR_SUFFIX }
}
