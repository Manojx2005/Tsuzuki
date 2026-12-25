package eu.kanade.tachiyomi.tsuzuki.library

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import eu.kanade.domain.chapter.interactor.GetAvailableScanlators
import eu.kanade.domain.manga.interactor.GetExcludedScanlators
import eu.kanade.domain.manga.interactor.SetExcludedScanlators
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.data.AlternativeTitlesColumnAdapter
import tachiyomi.data.Chapters
import tachiyomi.data.Database
import tachiyomi.data.DateColumnAdapter
import tachiyomi.data.History
import tachiyomi.data.Mangas
import tachiyomi.data.MemoColumnAdapter
import tachiyomi.data.StringListColumnAdapter
import tachiyomi.data.UpdateStrategyColumnAdapter
import tachiyomi.data.anime.AnimeDatabaseAdapters
import tachiyomi.data.chapter.ChapterRepositoryImpl
import tachiyomi.data.manga.MangaRepositoryImpl
import tachiyomi.data.updates.UpdatesRepositoryImpl
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.manga.model.Manga

class ChapterGroupsTest {
    @Test
    fun `no group is a choice only beside named groups or while it is hidden`() {
        assertEquals(emptyList<String>(), chapterGroupChoices(setOf(""), emptySet()))
        assertEquals(listOf("alpha", "Beta", ""), chapterGroupChoices(setOf("", "Beta", "alpha"), emptySet()))
        assertEquals(listOf("Beta"), chapterGroupChoices(setOf("Beta"), setOf("Old group")))
        assertEquals(listOf(""), chapterGroupChoices(setOf(""), setOf("")))
        assertEquals(listOf("Beta", ""), chapterGroupChoices(setOf("Beta"), setOf("")))
    }

    @Test
    fun `chapters without a group are offered and hidden, whether stored as missing or empty`() = book { _, db ->
        assertEquals(setOf("Alpha", "Beta", ""), GetAvailableScanlators(ChapterRepositoryImpl(db)).await(BOOK))
        assertEquals(listOf("alpha", "beta", "empty", "missing"), db.visible())

        SetExcludedScanlators(db).await(BOOK, setOf(""))
        assertEquals(listOf("alpha", "beta"), db.visible())
        assertEquals(setOf(""), GetExcludedScanlators(db).await(BOOK))

        SetExcludedScanlators(db).await(BOOK, setOf("Alpha"))
        assertEquals(listOf("beta", "empty", "missing"), db.visible())

        SetExcludedScanlators(db).await(BOOK, emptySet())
        assertEquals(listOf("alpha", "beta", "empty", "missing"), db.visible())
    }

    @Test
    fun `counts leave hidden chapters out after hiding, adding, reading and deleting`() = book { driver, db ->
        val books = MangaRepositoryImpl(db)
        SetExcludedScanlators(db).await(BOOK, setOf(""))
        books.refreshLibraryCacheForManga(BOOK)
        assertEquals(2L to 1L, db.counts())
        books.refreshLibraryCacheForMangas(listOf(BOOK))
        assertEquals(2L to 1L, db.counts())
        books.refreshLibraryCache()
        assertEquals(2L to 1L, db.counts())

        driver.chapter("new-missing", null, read = 1)
        driver.chapter("new-alpha", "Alpha", read = 0)
        assertEquals(3L to 1L, db.counts())

        driver.sql("UPDATE chapters SET read = 1 WHERE name IN ('missing', 'new-alpha')")
        assertEquals(3L to 2L, db.counts())

        driver.sql("DELETE FROM chapters WHERE name IN ('empty', 'new-alpha')")
        assertEquals(2L to 1L, db.counts())
    }

    @Test
    fun `Updates hides them with the other hidden groups`() = book { _, db ->
        SetExcludedScanlators(db).await(BOOK, setOf(""))
        val shown = listOf(true, false).map { hide ->
            UpdatesRepositoryImpl(db).subscribeAll(0, 10, 0, null, null, null, hide, emptyList(), emptyList())
                .first().map { it.chapterName }.sorted()
        }
        assertEquals(listOf(listOf("alpha", "beta"), listOf("alpha", "beta", "empty", "missing")), shown)
    }

    @Test
    fun `Updates knows a chapter's number, to name one without a name`() = book { driver, db ->
        driver.sql("UPDATE chapters SET name = '', chapter_number = 12.5 WHERE name = 'alpha'")
        val updates = UpdatesRepositoryImpl(db)
        val all = updates.subscribeAll(0, 10, 0, null, null, null, false, emptyList(), emptyList()).first()
        val unread = updates.awaitWithRead(read = false, after = 0, limit = 10, offset = 0)
        val read = updates.awaitWithRead(read = true, after = 0, limit = 10, offset = 0)
        assertEquals(12.5, all.single { it.chapterName.isEmpty() }.chapterNumber)
        assertEquals(12.5, (unread + read).single { it.chapterName.isEmpty() }.chapterNumber)
    }

    @Test
    fun `a backup keeps the choice`() {
        val bytes = ProtoBuf.encodeToByteArray(
            BackupManga.serializer(),
            BackupManga(1, "/book").apply { excludedScanlators = listOf("", "Alpha") },
        )
        val restored = ProtoBuf.decodeFromByteArray(BackupManga.serializer(), bytes)
        assertEquals(listOf("", "Alpha"), restored.excludedScanlators)
    }

    @Test
    fun `restoring a backup also excludes hidden groups from its library counts`() = book { _, db ->
        val chapters = GetChaptersByMangaId(ChapterRepositoryImpl(db))
        val restorer = MangaRestorer(
            database = db,
            getCategories = mockk { coEvery { await() } returns emptyList() },
            getMangaByUrlAndSourceId = GetMangaByUrlAndSourceId(MangaRepositoryImpl(db)),
            getChaptersByMangaId = chapters,
            updateManga = mockk(relaxed = true),
            getTracks = mockk { coEvery { await(any()) } returns emptyList() },
            insertTrack = mockk(),
            fetchInterval = FetchInterval(chapters),
        )
        val id = restorer.restore(
            BackupManga(101, "/restored").apply {
                excludedScanlators = listOf("")
                this.chapters = listOf(
                    BackupChapter("/hidden", "Hidden").apply { read = true },
                    BackupChapter("/shown", "Shown").apply { scanlator = "Group" },
                )
            },
            emptyList(),
        )

        val restored = requireNotNull(MangaRepositoryImpl(db).getLibraryMangaById(id))
        assertEquals(1L, restored.totalChapters)
        assertEquals(0L, restored.readCount)
    }

    private suspend fun Database.visible() =
        ChapterRepositoryImpl(this).getChapterByMangaId(BOOK, applyScanlatorFilter = true).map { it.name }.sorted()

    private suspend fun Database.counts() =
        MangaRepositoryImpl(this).getLibraryMangaById(BOOK)!!.let { it.totalChapters to it.readCount }

    @Test
    fun `a source list only changes the title of a book that has no chapters here`() = book { driver, db ->
        val books = MangaRepositoryImpl(db)
        driver.sql("UPDATE mangas SET favorite = 0")
        val listed = Manga.create().copy(source = 101, url = "/book", title = "Bo...")

        // Twice: seeing it once marks the book as not loaded again
        repeat(2) { assertEquals("Book", books.insertNetworkManga(listOf(listed)).single().title) }

        driver.sql("DELETE FROM chapters")
        assertEquals("Bo...", books.insertNetworkManga(listOf(listed)).single().title)
    }

    private fun book(block: suspend (JdbcSqliteDriver, Database) -> Unit) = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            Database.Schema.create(driver).await()
            driver.sql(
                """
                INSERT INTO mangas(_id, source, url, title, status, favorite, initialized, viewer,
                    chapter_flags, cover_last_modified, date_added)
                VALUES ($BOOK, 101, '/book', 'Book', 1, 1, 1, 0, 0, 0, 1)
                """.trimIndent(),
            )
            driver.chapter("alpha", "Alpha", read = 1)
            driver.chapter("beta", "Beta", read = 0)
            driver.chapter("empty", "", read = 1)
            driver.chapter("missing", null, read = 0)
            block(
                driver,
                Database(
                    driver = driver,
                    anime_historyAdapter = AnimeDatabaseAdapters.history,
                    animesAdapter = AnimeDatabaseAdapters.animes,
                    episodesAdapter = AnimeDatabaseAdapters.episodes,
                    chaptersAdapter = Chapters.Adapter(MemoColumnAdapter),
                    historyAdapter = History.Adapter(DateColumnAdapter),
                    mangasAdapter = Mangas.Adapter(
                        genreAdapter = StringListColumnAdapter,
                        alternative_titlesAdapter = AlternativeTitlesColumnAdapter,
                        update_strategyAdapter = UpdateStrategyColumnAdapter,
                        memoAdapter = MemoColumnAdapter,
                    ),
                ),
            )
        }
    }

    private suspend fun JdbcSqliteDriver.chapter(name: String, group: String?, read: Int) = sql(
        """
        INSERT INTO chapters(manga_id, url, name, scanlator, read, bookmark, last_page_read,
            chapter_number, source_order, date_fetch, date_upload)
        VALUES ($BOOK, '/$name', '$name', ${group?.let { "'$it'" } ?: "NULL"}, $read, 0, 0, 1, 0, 100, 200)
        """.trimIndent(),
    )

    private suspend fun JdbcSqliteDriver.sql(statement: String) {
        execute(null, statement, 0).await()
    }

    private companion object {
        const val BOOK = 11L
    }
}
