package eu.kanade.tachiyomi.tsuzuki.download

import eu.kanade.tachiyomi.data.download.model.Download
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga

class DownloadNamesTest {

    private val queued = Download(
        source = mockk(),
        mangaId = 1,
        mangaTitle = "Old title",
        chapterId = 11,
        chapterName = "Chapter 5",
        chapterUrl = "/5",
        chapterScanlator = "Group",
        chapterDateUpload = 0,
        chapterNumber = 5.0,
    )

    @Test
    fun `a chapter renamed while it waited is saved under its new name`() {
        val manga = Manga.create().copy(id = 1, title = "New title")
        val chapter = Chapter.create().copy(id = 11, name = "Chapter 5: The end", scanlator = null, url = "/5")

        queued.currentNames(manga, chapter) shouldBe
            DownloadNames("New title", "Chapter 5: The end", chapterScanlator = null, chapterUrl = "/5")
    }

    @Test
    fun `a chapter that is no longer in the database keeps the names it was queued with`() {
        queued.currentNames(null, null) shouldBe DownloadNames("Old title", "Chapter 5", "Group", "/5")
    }
}
