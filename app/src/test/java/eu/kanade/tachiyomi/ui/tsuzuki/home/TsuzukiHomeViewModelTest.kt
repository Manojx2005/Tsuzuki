package eu.kanade.tachiyomi.ui.tsuzuki.home

import android.app.Application
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.tsuzuki.ReadingDays
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.source.service.SourceManager
import java.time.LocalDate
import java.util.Date

/** Which books Home shows and what it says about them. */
class TsuzukiHomeViewModelTest {

    private val now = System.currentTimeMillis()
    private val viewModels = mutableListOf<TsuzukiHomeViewModel>()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkStatic(ContextCompat::class)
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
    }

    /** Work still running would come back to a main thread that is gone, and fail a later test. */
    @AfterEach
    fun tearDown() {
        runBlocking { viewModels.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `books read last come first, once each, then the rest of the library`() {
        val state = home(
            history = listOf(
                read(1, chapter = 11, ago = 5_000),
                read(2, chapter = 21, ago = 1_000),
                read(1, 12, 9_000),
            ),
            library = listOf(owned(1), owned(2), owned(3, lastRead = 10), owned(4, lastRead = 20)),
        )

        state.books.map { it.mangaId } shouldContainExactly listOf(2, 1, 4, 3)
        state.books.map { it.chapterId } shouldContainExactly listOf(21L, 11L, null, null)
        state.fromHistory shouldBe true
        state.libraryCount shouldBe 4
    }

    @Test
    fun `nine books at most`() {
        val state = home(
            history = (1L..12L).map { read(it, chapter = it * 10, ago = it * 1_000) },
            library = (1L..20L).map { owned(it) },
        )

        state.books.map { it.mangaId } shouldContainExactly (1L..9L).toList()
    }

    @Test
    fun `a chapter counts as new only when it is unread and arrived after the last reading`() {
        val lastRead = now - 5_000
        val state = home(
            history = listOf(read(1, chapter = 11, ago = 5_000)),
            library = listOf(owned(1, total = 4, read = 1)),
            chapters = listOf(
                chapter(11, fetched = lastRead - 100, read = true),
                chapter(12, fetched = lastRead - 100),
                chapter(13, fetched = lastRead + 100),
                chapter(14, fetched = lastRead + 100, read = true),
            ),
        )

        state.books.single().unread shouldBe 1
        state.books.single().progress shouldBe 0.25f
    }

    @Test
    fun `a book without chapters has no progress instead of a wrong one`() {
        home(library = listOf(owned(1, total = 0))).books.single().progress shouldBe null
    }

    @Test
    fun `today leaves out reading from other days, also in a chapter read again today`() {
        val today = LocalDate.now()
        val state = home(
            history = listOf(read(1, 11, ago = 0, minutes = 47)),
            library = listOf(owned(1)),
            minutes = mapOf(today to 7L, today.minusDays(1) to 40L),
        )

        state.todayMinutes shouldBe 7
    }

    @Test
    fun `a new install is empty and not loading`() {
        home().run {
            isEmpty shouldBe true
            fromHistory shouldBe false
            newChapters shouldBe 3
        }
    }

    private fun home(
        history: List<HistoryWithRelations> = emptyList(),
        library: List<LibraryManga> = emptyList(),
        chapters: List<Chapter> = emptyList(),
        minutes: Map<LocalDate, Long> = emptyMap(),
    ): HomeState {
        val context = mockk<Application>()
        every { ContextCompat.getContextForLanguage(any()) } returns context
        every { context.stringResource(any(), *anyVararg()) } returns "text"
        val viewModel = TsuzukiHomeViewModel(
            getHistory = mockk<GetHistory> { every { subscribe(any(), any<Long>()) } returns flowOf(history) },
            getLibraryManga = mockk<GetLibraryManga> { every { subscribe() } returns flowOf(library) },
            libraryPreferences = mockk<LibraryPreferences> {
                every { newUpdatesCount } returns mockk { every { changes() } returns flowOf(3) }
            },
            getNextChapters = mockk(),
            getChaptersByMangaId = mockk<GetChaptersByMangaId> { coEvery { await(any(), any()) } returns chapters },
            sourceManager = mockk<SourceManager> {
                every { getOrStub(any()) } returns mockk { every { name } returns "Source" }
            },
            context = context,
            readingDays = ReadingDays(InMemoryPreferenceStore()).apply {
                minutes.forEach { (day, read) -> add(day, read * 60_000L) }
            },
        )
        viewModels += viewModel
        return runBlocking { withTimeout(5_000) { viewModel.state.first { !it.loading } } }
    }

    private fun read(book: Long, chapter: Long, ago: Long, minutes: Long = 0) = HistoryWithRelations(
        id = chapter,
        chapterId = chapter,
        mangaId = book,
        title = "Book $book",
        chapterNumber = 1.0,
        readAt = Date(now - ago),
        readDuration = minutes * 60_000,
        coverData = MangaCover(book, 0, isMangaFavorite = true, url = null, lastModified = 0),
        chapterRead = false,
        lastPageRead = 0,
        isNovel = true,
    )

    private fun owned(book: Long, total: Long = 10, read: Long = 0, lastRead: Long = 0) = LibraryManga(
        manga = Manga.create().copy(id = book, title = "Book $book"),
        categories = emptyList(),
        totalChapters = total,
        readCount = read,
        bookmarkCount = 0,
        latestUpload = 0,
        chapterFetchedAt = 0,
        lastRead = lastRead,
    )

    private fun chapter(id: Long, fetched: Long, read: Boolean = false) =
        Chapter.create().copy(id = id, name = "Chapter $id", dateFetch = fetched, read = read)
}
