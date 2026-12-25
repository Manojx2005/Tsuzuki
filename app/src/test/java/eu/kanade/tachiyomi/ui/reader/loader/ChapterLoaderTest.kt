package eu.kanade.tachiyomi.ui.reader.loader

import android.content.Context
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import java.io.IOException

class ChapterLoaderTest {

    @Test
    fun `trying a failed chapter again lets go of the loader that failed`() = runBlocking {
        val source = mockk<CatalogueSource>(relaxed = true) {
            every { isNovelSource } returns true
            coEvery { getPageList(any()) } throws IOException("offline")
        }
        val downloads = mockk<DownloadManager> {
            every { isChapterDownloaded(any(), any(), any(), any(), any(), any()) } returns false
        }
        val loader = ChapterLoader(
            mockk<Context>(relaxed = true),
            downloads,
            mockk(),
            Manga.create(),
            source,
            mockk(),
            mockk(),
        )
        val chapter = ReaderChapter(Chapter.create())

        runCatching { loader.loadChapter(chapter) }
        val failed = chapter.pageLoader!!
        assertFalse(failed.isRecycled)
        runCatching { loader.loadChapter(chapter) }

        assertTrue(failed.isRecycled)
        assertFalse(chapter.pageLoader!!.isRecycled)
    }
}
