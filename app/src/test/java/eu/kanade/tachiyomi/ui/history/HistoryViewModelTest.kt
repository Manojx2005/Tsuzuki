package eu.kanade.tachiyomi.ui.history

import eu.kanade.tachiyomi.source.Source
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.interactor.RemoveHistory
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.source.service.SourceManager
import java.util.Date

class HistoryViewModelTest {

    private val removeHistory = mockk<RemoveHistory> { coEvery { await(any<HistoryWithRelations>()) } returns Unit }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `selected entries are removed when the undo runs out, without the screen`() {
        val undone = CompletableDeferred<Boolean>()

        viewModel().removeFromHistoryUnless(listOf(row(1), row(2))) { undone.await() }
        undone.complete(false)

        coVerify(timeout = 5_000, exactly = 1) { removeHistory.await(row(1)) }
        coVerify(timeout = 5_000, exactly = 1) { removeHistory.await(row(2)) }
    }

    @Test
    fun `undo keeps the selected entries`() {
        viewModel().removeFromHistoryUnless(listOf(row(1))) { true }

        coVerify(exactly = 0) { removeHistory.await(any<HistoryWithRelations>()) }
    }

    private fun viewModel(history: List<HistoryWithRelations> = emptyList()) = HistoryViewModel(
        addTracks = mockk(),
        getCategories = mockk(),
        getChapter = mockk(),
        getDuplicateLibraryManga = mockk(),
        getHistory = mockk<GetHistory> {
            every { subscribe(any(), any<Long>()) } answers { flowOf(history.take(secondArg<Long>().toLimit())) }
        },
        getManga = mockk(),
        getNextChapters = mockk(),
        libraryPreferences = mockk<LibraryPreferences> {
            every { historyGroupByNovel } returns mockk { every { get() } returns false }
        },
        removeHistory = removeHistory,
        setMangaCategories = mockk(),
        updateManga = mockk(),
        sourceManager = mockk<SourceManager> {
            every { getOrStub(any()) } answers {
                val novels = firstArg<Long>() == NOVELS
                mockk<Source> { every { isNovelSource } returns novels }
            }
        },
    )

    private fun Long.toLimit() = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    private fun row(id: Long, source: Long = MANGA) = HistoryWithRelations(
        id = id,
        chapterId = id,
        mangaId = id,
        title = "Book $id",
        chapterNumber = 1.0,
        readAt = Date(1_000_000 - id),
        readDuration = 0,
        coverData = MangaCover(mangaId = id, sourceId = source, isMangaFavorite = true, url = null, lastModified = 0),
        chapterRead = false,
        lastPageRead = 0,
        isNovel = source == NOVELS,
    )

    private companion object {
        const val MANGA = 1L
        const val NOVELS = 2L
    }
}
