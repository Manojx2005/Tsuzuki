package eu.kanade.domain.chapter.interactor

import eu.kanade.domain.manga.interactor.GetExcludedScanlators
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.online.HttpSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.ShouldUpdateDbChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga

/** J1: a site that changes the addresses of its chapters must not cost what was read. */
class SyncChaptersNewAddressTest {
    private val chapters = mockk<ChapterRepository>(relaxed = true)

    private suspend fun sync(
        vararg now: SChapter,
        source: Source = mockk(relaxed = true) { every { id } returns 9 },
    ) {
        val getChapters = mockk<GetChaptersByMangaId>()
        coEvery { getChapters.await(any(), any()) } returns listOf(
            Chapter.create().copy(id = 1, mangaId = 1, url = "old", name = "old", chapterNumber = 1.0, read = true),
        )
        val excluded = mockk<GetExcludedScanlators>()
        coEvery { excluded.await(any()) } returns emptySet()
        val preferences = mockk<LibraryPreferences>(relaxed = true)
        every { preferences.reversedChapterSources.get() } returns emptySet()
        every { preferences.markDuplicateReadChapterAsRead.get() } returns emptySet()
        SyncChaptersWithSource(
            downloadManager = mockk(relaxed = true) { every { getQueuedDownloadOrNull(any()) } returns null },
            downloadProvider = mockk(relaxed = true),
            chapterRepository = chapters,
            shouldUpdateDbChapter = ShouldUpdateDbChapter(),
            updateManga = mockk(relaxed = true),
            updateChapter = mockk(relaxed = true),
            getChaptersByMangaId = getChapters,
            getExcludedScanlators = excluded,
            libraryPreferences = preferences,
            translatedChapterRepository = mockk(relaxed = true),
        ).await(now.toList(), Manga.create().copy(id = 1), source)
    }

    private fun listed(url: String, number: Float) = SChapter.create().apply {
        this.url = url
        name = url
        chapter_number = number
    }

    @Test
    fun `the old chapters go after the new ones are saved as read`() = runTest {
        coEvery { chapters.addAll(any()) } answers { firstArg() }

        sync(listed("new", 1f))

        coVerifyOrder {
            chapters.addAll(match { added -> added.single().let { it.url == "new" && it.read } })
            chapters.removeChaptersWithIds(listOf(1L))
        }
    }

    @Test
    fun `the old chapters stay when the new ones could not be saved`() = runTest {
        coEvery { chapters.addAll(any()) } returns emptyList()

        sync(listed("new", 1f))

        coVerify(exactly = 0) { chapters.removeChaptersWithIds(any()) }
    }

    @Test
    fun `an address the source changes while it is read is not a new chapter`() = runTest {
        coEvery { chapters.addAll(any()) } answers { firstArg() }
        val source = mockk<HttpSource>(relaxed = true) {
            every { id } returns 9
            @Suppress("DEPRECATION")
            every { prepareNewChapter(any(), any()) } answers { firstArg<SChapter>().url = "old" }
        }

        sync(listed("raw/1", 1f), listed("raw/2", 1f), source = source)

        coVerify(exactly = 0) { chapters.addAll(any()) }
        coVerify(exactly = 0) { chapters.removeChaptersWithIds(any()) }
    }
}
