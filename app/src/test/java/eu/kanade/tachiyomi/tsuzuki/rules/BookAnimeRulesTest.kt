package eu.kanade.tachiyomi.tsuzuki.rules

import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.DownloadPendingDeleter
import eu.kanade.tachiyomi.tsuzuki.anime.animeMayDeleteAfterWatched
import eu.kanade.tachiyomi.tsuzuki.anime.animeShelfAllowed
import eu.kanade.tachiyomi.tsuzuki.anime.firstUnwatchedEpisode
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import mihon.domain.chapter.interactor.FilterChaptersForDownload
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga

class BookAnimeRulesTest {
    private val book = Manga.create().copy(id = 1L, favorite = true)
    private val knownShelves = setOf(0L, 1L, 2L)

    @Test
    fun `chapter and episode auto-download agree on selected and excluded shelves`() = runTest {
        val cases = listOf(
            ShelfCase(setOf(1), allowed = true),
            ShelfCase(setOf(1, 2), included = setOf("1"), allowed = true),
            ShelfCase(setOf(2), included = setOf("1"), allowed = false),
            ShelfCase(setOf(1, 2), included = setOf("1"), excluded = setOf("2"), allowed = false),
            ShelfCase(emptySet(), included = setOf("0"), allowed = true),
            ShelfCase(emptySet(), excluded = setOf("0"), allowed = false),
        )
        for (case in cases) {
            assertEquals(case.allowed, bookMayDownload(case), case.toString())
            assertEquals(case.allowed, animeShelfAllowed(case.shelves, case.included, case.excluded, knownShelves))
        }
    }

    @Test
    fun `an unknown included shelf keeps its separate book and anime behavior`() = runTest {
        val case = ShelfCase(setOf(1), included = setOf("9"), allowed = false)

        assertFalse(bookMayDownload(case))
        assertTrue(animeShelfAllowed(case.shelves, case.included, case.excluded, knownShelves))
    }

    @Test
    fun `bookmark protection and shelf exclusion apply to completed chapters and episodes`() = runTest {
        val cases = listOf(
            DeleteCase(setOf(1), allowed = true),
            DeleteCase(setOf(1), bookmarked = true, allowed = false),
            DeleteCase(setOf(1), bookmarked = true, deleteBookmarked = true, allowed = true),
            DeleteCase(setOf(1, 2), excluded = setOf("2"), allowed = false),
        )
        for (case in cases) {
            val read = Chapter.create().copy(id = 1, read = true, bookmark = case.bookmarked)
            assertBookDeletion(case, read, expected = listOf(read).takeIf { case.allowed }.orEmpty())
            assertEquals(
                case.allowed,
                animeMayDeleteAfterWatched(case.bookmarked, case.shelves, case.deleteBookmarked, case.excluded),
            )
        }
    }

    @Test
    fun `uncategorized deletion has different default handling for books and anime`() = runTest {
        val case = DeleteCase(emptySet(), excluded = setOf("0"), allowed = true)
        val read = Chapter.create().copy(id = 1, read = true)

        assertBookDeletion(case, read, expected = listOf(read))
        assertFalse(animeMayDeleteAfterWatched(false, case.shelves, false, case.excluded))
    }

    @Test
    fun `excluded shelves protect read chapters while unread chapters can still be removed`() = runTest {
        val case = DeleteCase(setOf(2), excluded = setOf("2"), allowed = false)
        val unread = Chapter.create().copy(id = 2, read = false)

        assertBookDeletion(case, unread, expected = listOf(unread))
    }

    @Test
    fun `first unfinished chapter and episode use playback order`() = runTest {
        val chapters = listOf(chapter(3, 0, false), chapter(2, 1, false), chapter(1, 2, true))
        val episodes = listOf(episode(3, false), episode(2, false), episode(1, true))

        assertEquals(2L, nextChapters(chapters).await(book.id).firstOrNull()?.id)
        assertEquals(2L, firstUnwatchedEpisode(episodes, emptySet())?.id)
    }

    @Test
    fun `book resume can open a finished successor while anime start skips it`() = runTest {
        val chapters = listOf(chapter(3, 0, false), chapter(2, 1, true), chapter(1, 2, true))
        val episodes = listOf(episode(3, false), episode(2, true), episode(1, true))

        assertEquals(2L, nextChapters(chapters).await(book.id, 1, onlyUnread = false).firstOrNull()?.id)
        assertEquals(3L, firstUnwatchedEpisode(episodes, emptySet())?.id)
    }

    private suspend fun bookMayDownload(case: ShelfCase): Boolean {
        val preferences = DownloadPreferences(InMemoryPreferenceStore()).apply {
            downloadNewChapters.set(true)
            downloadNewChapterCategories.set(case.included)
            downloadNewChapterCategoriesExclude.set(case.excluded)
        }
        val interactor = FilterChaptersForDownload(mockk(), preferences, categories(case.shelves))
        return interactor.await(book, listOf(chapter(1, 0, false))).isNotEmpty()
    }

    private suspend fun assertBookDeletion(case: DeleteCase, chapter: Chapter, expected: List<Chapter>) {
        val preferences = DownloadPreferences(InMemoryPreferenceStore()).apply {
            removeBookmarkedChapters.set(case.deleteBookmarked)
            removeExcludeCategories.set(case.excluded)
        }
        // Exercise the real queue entry point without initializing Android storage or the background downloader.
        val pending = mockk<DownloadPendingDeleter>(relaxUnitFun = true)
        val manager = mockk<DownloadManager>()
        setDownloadDependency(manager, "pendingDeleter", pending)
        setDownloadDependency(manager, "downloadPreferences", preferences)
        setDownloadDependency(manager, "getCategories", categories(case.shelves))
        coEvery { manager["getChaptersToDelete"](any<List<Chapter>>(), any<Manga>()) } coAnswers { callOriginal() }
        coEvery { manager.enqueueChaptersToDelete(any(), any()) } coAnswers { callOriginal() }

        manager.enqueueChaptersToDelete(listOf(chapter), book)

        verify(exactly = 1) { pending.addChapters(expected, book) }
    }

    private fun setDownloadDependency(manager: DownloadManager, name: String, value: Any) {
        val property = DownloadManager::class.java.getDeclaredField(name)
        property.isAccessible = true
        property.set(manager, value)
    }

    private fun categories(ids: Set<Long>): GetCategories = mockk {
        coEvery { await(book.id) } returns ids.map { Category(it, "", 0, 0) }
    }

    private fun nextChapters(chapters: List<Chapter>): GetNextChapters {
        val chapterLookup = mockk<GetChaptersByMangaId> {
            coEvery { await(book.id, applyScanlatorFilter = true) } returns chapters
        }
        val bookLookup = mockk<GetManga> { coEvery { await(book.id) } returns book }
        return GetNextChapters(chapterLookup, bookLookup, mockk())
    }

    private fun chapter(id: Long, order: Long, read: Boolean): Chapter =
        Chapter.create().copy(id = id, mangaId = book.id, sourceOrder = order, read = read)

    private fun episode(id: Long, seen: Boolean): Episode =
        Episode(animeId = 1, url = "/$id", name = "", id = id, seen = seen, episodeNumber = id.toDouble())

    private data class ShelfCase(
        val shelves: Set<Long>,
        val included: Set<String> = emptySet(),
        val excluded: Set<String> = emptySet(),
        val allowed: Boolean,
    )

    private data class DeleteCase(
        val shelves: Set<Long>,
        val bookmarked: Boolean = false,
        val deleteBookmarked: Boolean = false,
        val excluded: Set<String> = emptySet(),
        val allowed: Boolean,
    )
}
