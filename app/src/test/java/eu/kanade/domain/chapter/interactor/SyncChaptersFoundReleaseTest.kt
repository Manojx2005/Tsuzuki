package eu.kanade.domain.chapter.interactor

import eu.kanade.domain.manga.interactor.GetExcludedScanlators
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.SChapter
import io.mockk.coEvery
import io.mockk.coVerify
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

/** P3.2: only a chapter that is new moves the next check on to the following release. */
class SyncChaptersFoundReleaseTest {
    private val updateManga = mockk<UpdateManga>(relaxed = true)

    private fun stored(url: String, number: Double) =
        Chapter.create().copy(id = number.toLong(), mangaId = 1, url = url, name = url, chapterNumber = number)

    private fun listed(url: String, number: Float, group: String? = null) = SChapter.create().apply {
        this.url = url
        name = url
        chapter_number = number
        scanlator = group
    }

    private suspend fun sync(before: List<Chapter>, vararg now: SChapter) {
        val chapters = mockk<ChapterRepository>(relaxed = true)
        coEvery { chapters.addAll(any()) } answers { firstArg() }
        val getChapters = mockk<GetChaptersByMangaId>()
        coEvery { getChapters.await(any(), any()) } returns before
        val excluded = mockk<GetExcludedScanlators>()
        coEvery { excluded.await(any()) } returns setOf("Hidden")
        val preferences = mockk<LibraryPreferences>(relaxed = true)
        every { preferences.reversedChapterSources.get() } returns emptySet()
        every { preferences.markDuplicateReadChapterAsRead.get() } returns emptySet()
        SyncChaptersWithSource(
            downloadManager = mockk(relaxed = true) { every { getQueuedDownloadOrNull(any()) } returns null },
            downloadProvider = mockk(relaxed = true),
            chapterRepository = chapters,
            shouldUpdateDbChapter = ShouldUpdateDbChapter(),
            updateManga = updateManga,
            updateChapter = mockk(relaxed = true),
            getChaptersByMangaId = getChapters,
            getExcludedScanlators = excluded,
            libraryPreferences = preferences,
            translatedChapterRepository = mockk(relaxed = true),
        ).await(now.toList(), Manga.create().copy(id = 1), mockk<Source>(relaxed = true) { every { id } returns 9 })
    }

    private fun verifyFound(found: Boolean) =
        coVerify(exactly = 1) { updateManga.awaitUpdateFetchInterval(any(), any(), any(), any(), found) }

    @Test
    fun `a new chapter counts`() = runTest {
        sync(listOf(stored("a", 1.0)), listed("b", 2f), listed("a", 1f))
        verifyFound(true)
    }

    @Test
    fun `the first list does not count`() = runTest {
        sync(emptyList(), listed("b", 2f), listed("a", 1f))
        verifyFound(false)
    }

    @Test
    fun `a chapter listed again under a new address does not count`() = runTest {
        sync(listOf(stored("a", 1.0)), listed("a-new", 1f))
        verifyFound(false)
    }

    @Test
    fun `a chapter of a hidden group does not count`() = runTest {
        sync(listOf(stored("a", 1.0)), listed("b", 2f, "Hidden"), listed("a", 1f))
        verifyFound(false)
    }
}
