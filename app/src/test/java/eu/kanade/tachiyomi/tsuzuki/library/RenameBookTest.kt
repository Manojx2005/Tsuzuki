package eu.kanade.tachiyomi.tsuzuki.library

import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.reader.quote.QuoteManager
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.translation.repository.TranslatedChapterRepository
import java.io.IOException

class RenameBookTest {

    private val downloads = mockk<DownloadManager>(relaxed = true) {
        coEvery { keepQueuedWhile(any(), any(), any()) } coAnswers { thirdArg<suspend () -> Unit>()() }
    }
    private val source = mockk<Source> { every { this@mockk.toString() } returns "Site (EN)" }
    private val sources = mockk<SourceManager> { every { getOrStub(5) } returns source }
    private val translations = mockk<TranslatedChapterRepository>(relaxed = true)
    private val quotes = mockk<QuoteManager>(relaxed = true)
    private val book = Manga.create().copy(id = 1, source = 5, title = "Old")
    private val rename = RenameBook(downloads, sources, translations, quotes)

    @Test
    fun `everything stored under the title moves before the title is saved`() = runTest {
        var saved = false
        coEvery { translations.renameNovel("Site (EN)", "Old", "New") } coAnswers { saved shouldBe false }

        rename.await(book, "New") { saved = true }

        saved shouldBe true
        coVerify(exactly = 1) { downloads.renameManga(book, "New") }
        coVerify(exactly = 1) { translations.renameNovel("Site (EN)", "Old", "New") }
        verify(exactly = 1) { quotes.renameNovel("Site (EN)", "Old", "New") }
    }

    @Test
    fun `files that can't be moved don't keep the title from changing`() = runTest {
        var saved = false
        coEvery { downloads.renameManga(any(), any()) } throws IOException("no storage")

        rename.await(book, "New") { saved = true }

        saved shouldBe true
        verify(exactly = 1) { quotes.renameNovel("Site (EN)", "Old", "New") }
    }

    @Test
    fun `the same title moves nothing`() = runTest {
        var saved = false
        rename.await(book, "Old") { saved = true }

        saved shouldBe true
        coVerify(exactly = 0) { downloads.renameManga(any(), any()) }
    }

    @Test
    fun `a rename that was started finishes when the page is closed`() = runTest {
        var saved = false
        val page = launch {
            coEvery { downloads.renameManga(any(), any()) } coAnswers { delay(100) }
            rename.await(book, "New") { saved = true }
        }
        delay(50)
        page.cancelAndJoin()

        saved shouldBe true
    }
}
