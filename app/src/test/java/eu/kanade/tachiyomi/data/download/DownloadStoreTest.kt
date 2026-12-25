package eu.kanade.tachiyomi.data.download

import android.content.Context
import android.content.SharedPreferences
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.CatalogueSource
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.interactor.GetChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import kotlin.time.Duration.Companion.milliseconds

class DownloadStoreTest {

    private val saved = mutableMapOf<String, Any?>()
    private val loaded = mockk<CatalogueSource> { every { id } returns 1L }
    private val sourceManager = mockk<SourceManager>().also {
        every { it.get(any()) } returns null
        every { it.get(1L) } returns loaded
        every { it.sources } returns MutableStateFlow(listOf(loaded))
    }
    private val getManga = mockk<GetManga> {
        coEvery { await(any<Long>()) } answers {
            val id = firstArg<Long>()
            // Book 3 is no longer in the database, book 2 is of a source that isn't loaded
            if (id == 3L) null else Manga.create().copy(id = id, source = id, title = "Book $id")
        }
    }
    private val getChapter = mockk<GetChapter> {
        coEvery { await(any<Long>()) } answers {
            Chapter.create().copy(id = firstArg(), name = "Chapter", url = "/chapter")
        }
    }

    @Test
    fun `chapters whose source is not loaded stay saved`() {
        store().addAll(listOf(download(1, 11), download(2, 21), download(3, 31)))

        store().restore().map { it.chapterId } shouldBe listOf(11L)

        saved.keys shouldBe setOf("11", "21")
    }

    @Test
    fun `chapters queued while the queue is restored stay saved`() {
        store().addAll(listOf(download(1, 11)))
        val store = store()
        coEvery { getManga.await(1L) } answers {
            store.addAll(listOf(download(1, 12)))
            Manga.create().copy(id = 1, source = 1, title = "Book 1")
        }

        store.restore().map { it.chapterId } shouldBe listOf(11L)

        saved.keys shouldBe setOf("11", "12")
        store().restore().map { it.chapterId } shouldBe listOf(11L, 12L)
    }

    private fun store() = DownloadStore(
        context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns preferences() },
        sourceManager = sourceManager,
        json = Json,
        getManga = getManga,
        getChapter = getChapter,
        sourceWait = 1.milliseconds,
    )

    private fun preferences(): SharedPreferences {
        val editor = mockk<SharedPreferences.Editor>(relaxUnitFun = true)
        every { editor.putString(any(), any()) } answers {
            saved[firstArg()] = secondArg<String?>()
            editor
        }
        every { editor.remove(any()) } answers {
            saved.remove(firstArg<String>())
            editor
        }
        return mockk {
            every { all } answers { saved.toMutableMap() }
            every { edit() } returns editor
        }
    }

    private fun download(mangaId: Long, chapterId: Long) = Download(
        source = loaded,
        mangaId = mangaId,
        mangaTitle = "Book $mangaId",
        chapterId = chapterId,
        chapterName = "Chapter",
        chapterUrl = "/chapter",
        chapterScanlator = null,
        chapterDateUpload = 0,
        chapterNumber = 1.0,
    )
}
