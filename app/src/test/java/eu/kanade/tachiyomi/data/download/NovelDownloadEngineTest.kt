package eu.kanade.tachiyomi.data.download

import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.Page
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.download.service.NovelDownloadPreferences
import java.io.ByteArrayOutputStream

class NovelDownloadEngineTest {

    private val source = mockk<CatalogueSource> {
        every { id } returns 1L
        every { isNovelSource } returns true
    }
    private val engine = NovelDownloadEngine(
        context = mockk(),
        preferences = NovelDownloadPreferences(InMemoryPreferenceStore()).apply { downloadChapterImages().set(false) },
        translationPreferences = mockk(),
        translationService = mockk(),
    )

    @Test
    fun `a cleared queue forgets which novels were paused`() {
        val queue = listOf(download())
        engine.pause(1)
        engine.pickActive(queue, max = 2) shouldBe emptyList()

        engine.clearPauses()

        engine.pickActive(queue, max = 2) shouldBe queue
    }

    @Test
    fun `a chapter that came back empty is asked for again`() = runTest {
        val page = Page(0, "/chapter")
        val download = download().apply { pages = listOf(page) }
        coEvery { source.fetchPageText(page) } returnsMany listOf(" ", "<p>Text</p>")
        val written = ByteArrayOutputStream()
        val file = mockk<UniFile> {
            every { openOutputStream() } returns written
            every { uri } returns mockk()
        }
        val folder = mockk<UniFile> { every { createFile(any()) } returns file }

        engine.fetchPage(page, download, folder) shouldBe true
        (page.status is Page.State.Error) shouldBe true

        engine.fetchPage(page, download, folder) shouldBe true
        page.status shouldBe Page.State.Ready
        written.toString() shouldBe "<p>Text</p>"
    }

    private fun download() = Download(
        source = source,
        mangaId = 1,
        mangaTitle = "Book",
        chapterId = 11,
        chapterName = "Chapter",
        chapterUrl = "/chapter",
        chapterScanlator = null,
        chapterDateUpload = 0,
        chapterNumber = 1.0,
    ).apply { status = Download.State.QUEUE }
}
