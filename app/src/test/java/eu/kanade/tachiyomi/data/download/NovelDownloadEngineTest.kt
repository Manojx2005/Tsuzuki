package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.CatalogueSource
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.download.service.NovelDownloadPreferences

class NovelDownloadEngineTest {

    private val source = mockk<CatalogueSource> {
        every { id } returns 1L
        every { isNovelSource } returns true
    }
    private val engine = NovelDownloadEngine(
        context = mockk(),
        preferences = NovelDownloadPreferences(InMemoryPreferenceStore()),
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
