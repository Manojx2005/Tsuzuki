package eu.kanade.tachiyomi.tsuzuki.library

import android.app.Application
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.displayName
import eu.kanade.tachiyomi.ui.reader.quote.QuoteManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.translation.repository.TranslatedChapterRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Gives a book another title. Its saved chapters, quotes and translations are stored under the title, so they are
 * moved along, and what waits in the download queue stays there.
 */
internal class RenameBook(
    private val downloadManager: DownloadManager = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val translations: TranslatedChapterRepository = Injekt.get(),
    private val quotes: QuoteManager = QuoteManager(Injekt.get<Application>()),
) {

    /**
     * [saveTitle] stores the title in the database. A file that can't be moved doesn't keep the title from changing.
     * Finishes when the page of the book is closed meanwhile: files under a title that was never saved are lost.
     */
    suspend fun await(manga: Manga, newTitle: String, saveTitle: suspend () -> Unit) {
        if (manga.title == newTitle) return saveTitle()
        val sourceName = sourceManager.getOrStub(manga.source).displayName
        withContext(NonCancellable) {
            downloadManager.keepQueuedWhile(manga, newTitle) {
                attempt("downloads") { downloadManager.renameManga(manga, newTitle) }
                attempt("quotes") { quotes.renameNovel(sourceName, manga.title, newTitle) }
                attempt("translations") { translations.renameNovel(sourceName, manga.title, newTitle) }
                saveTitle()
            }
        }
    }

    private suspend fun attempt(what: String, move: suspend () -> Unit) {
        try {
            move()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Could not move the $what of a renamed book" }
        }
    }
}
