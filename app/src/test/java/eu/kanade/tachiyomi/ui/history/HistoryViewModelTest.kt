package eu.kanade.tachiyomi.ui.history

import androidx.lifecycle.viewModelScope
import eu.kanade.presentation.history.HistoryUiModel
import eu.kanade.tachiyomi.source.Source
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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

    private val viewModels = mutableListOf<HistoryViewModel>()
    private val removeHistory = mockk<RemoveHistory> { coEvery { await(any<HistoryWithRelations>()) } returns Unit }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    /** A list still loading on another thread would come back to a main thread that is gone, and fail a later test. */
    @AfterEach
    fun tearDown() {
        runBlocking { viewModels.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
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

    @Test
    fun `novels are found behind a page of manga`() {
        val history = (1L..60L).map { row(it) } + (61L..100L).map { row(it, NOVELS) }
        val viewModel = viewModel(history)

        viewModel.setFilter(HistoryFilter.NOVELS)
        viewModel.shownIds() shouldBe (61L..85L).toList()

        viewModel.loadNextPage()
        viewModel.shownIds(count = 40) shouldBe (61L..100L).toList()
    }

    @Test
    fun `a novel whose source is gone stays with the novels`() {
        val viewModel = viewModel(listOf(row(1), row(2, MANGA).copy(isNovel = true)))

        viewModel.setFilter(HistoryFilter.NOVELS)

        viewModel.shownIds(count = 1) shouldBe listOf(2L)
    }

    /** The books shown once the list holds [count] of them. */
    private fun HistoryViewModel.shownIds(count: Int = 25): List<Long> = runBlocking {
        withTimeout(5_000) {
            state.map { state -> state.list.orEmpty().filterIsInstance<HistoryUiModel.Item>().map { it.item } }
                .first { rows -> rows.size == count && rows.all { it.isNovel } }
                .map { it.id }
        }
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
    ).also { viewModel ->
        viewModels += viewModel
        runBlocking { withTimeout(5_000) { viewModel.state.first { it.list != null } } }
    }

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
