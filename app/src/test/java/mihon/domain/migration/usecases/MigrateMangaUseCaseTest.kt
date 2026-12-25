package mihon.domain.migration.usecases

import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import mihon.domain.migration.models.MigrationFlag
import mihon.domain.source.interactor.UpdateMangaFromRemote
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.track.interactor.GetTracks
import java.io.IOException

class MigrateMangaUseCaseTest {

    private class FakeSource(private val offline: Boolean) : Source {
        override val id = 1L
        override val name = "Fake"
        override suspend fun getPopularManga(page: Int): MangasPage = throw UnsupportedOperationException()
        override suspend fun getLatestUpdates(page: Int): MangasPage = throw UnsupportedOperationException()
        override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
            throw UnsupportedOperationException()
        override suspend fun getPageList(chapter: SChapter): List<Page> = throw UnsupportedOperationException()
        override suspend fun getMangaUpdate(
            manga: SManga,
            chapters: List<SChapter>,
            fetchDetails: Boolean,
            fetchChapters: Boolean,
        ): SMangaUpdate = if (offline) throw IOException("Offline") else SMangaUpdate(manga, chapters)
    }

    private val current = Manga.create().copy(id = 1, source = 1, title = "Old", favorite = true)
    private val target = Manga.create().copy(id = 2, source = 1, title = "New")
    private val updateManga = mockk<UpdateManga>(relaxed = true)
    private val downloadManager = mockk<DownloadManager>(relaxed = true)

    @Test
    fun `a book whose new source can not be reached is not migrated and keeps its downloads`() = runBlocking {
        migrate(offline = true) shouldBe false

        coVerify(exactly = 0) { updateManga.awaitAll(any()) }
        verify(exactly = 0) { downloadManager.deleteManga(any(), any(), any()) }
    }

    @Test
    fun `downloads are kept when the library could not be changed`() = runBlocking {
        coEvery { updateManga.awaitAll(any()) } returns false

        migrate(offline = false) shouldBe false

        verify(exactly = 0) { downloadManager.deleteManga(any(), any(), any()) }
    }

    @Test
    fun `downloads are deleted after the new book took the place of the old one`() = runBlocking {
        coEvery { updateManga.awaitAll(any()) } returns true

        migrate(offline = false) shouldBe true

        coVerifyOrder {
            updateManga.awaitAll(any())
            downloadManager.deleteManga(current, any(), any())
        }
    }

    private suspend fun migrate(offline: Boolean): Boolean {
        val source = FakeSource(offline)
        val sourceManager = mockk<SourceManager>().also {
            every { it.get(any()) } returns source
            every { it.getOrStub(any()) } returns source
        }
        val chapterRepository = mockk<ChapterRepository>(relaxed = true)
        coEvery { chapterRepository.getChapterByMangaId(any()) } returns emptyList()
        val mangaRepository = mockk<MangaRepository>(relaxed = true)
        coEvery { mangaRepository.getMangaById(any()) } returns target
        val getTracks = mockk<GetTracks>()
        coEvery { getTracks.await(any()) } returns emptyList()

        return MigrateMangaUseCase(
            sourcePreferences = mockk<SourcePreferences> {
                every { migrationFlags } returns mockk {
                    every { get() } returns setOf(MigrationFlag.REMOVE_DOWNLOAD)
                }
            },
            trackerManager = mockk(relaxed = true),
            sourceManager = sourceManager,
            downloadManager = downloadManager,
            updateManga = updateManga,
            getChaptersByMangaId = mockk(relaxed = true),
            updateChapter = mockk(relaxed = true),
            getCategories = mockk(relaxed = true),
            setMangaCategories = mockk(relaxed = true),
            getTracks = getTracks,
            insertTrack = mockk(relaxed = true),
            coverCache = mockk(relaxed = true),
            updateMangaFromRemote = UpdateMangaFromRemote(
                sourceManager = sourceManager,
                chapterRepository = chapterRepository,
                mangaRepository = mangaRepository,
                syncChaptersWithSource = mockk(relaxed = true),
                updateManga = updateManga,
                coverCache = mockk(relaxed = true),
                libraryPreferences = mockk(relaxed = true),
                downloadManager = downloadManager,
            ),
        )(current = current, target = target, replace = true)
    }
}
