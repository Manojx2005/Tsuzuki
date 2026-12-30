package eu.kanade.tachiyomi.data.backup.restore.restorers

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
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
import tachiyomi.data.track.TrackRepositoryImpl
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.InsertTrack

/** A restore over books that are already here: nothing is doubled, and nothing done since the backup is lost. */
class RestoreOverOwnDataTest {

    private lateinit var driver: JdbcSqliteDriver
    private lateinit var db: Database
    private lateinit var books: MangaRepositoryImpl
    private lateinit var chapters: GetChaptersByMangaId
    private lateinit var tracks: GetTracks
    private lateinit var restorer: MangaRestorer

    @BeforeEach
    fun setUp() = runBlocking {
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        db = driver.createTestDatabase()
        books = MangaRepositoryImpl(db)
        chapters = GetChaptersByMangaId(ChapterRepositoryImpl(db))
        tracks = GetTracks(TrackRepositoryImpl(db))
        restorer = MangaRestorer(
            database = db,
            getCategories = mockk { coEvery { await() } returns emptyList() },
            getMangaByUrlAndSourceId = GetMangaByUrlAndSourceId(books),
            getChaptersByMangaId = chapters,
            updateManga = mockk(relaxed = true),
            getTracks = tracks,
            insertTrack = InsertTrack(TrackRepositoryImpl(db)),
            fetchInterval = FetchInterval(chapters),
        )
    }

    @AfterEach
    fun tearDown() = driver.close()

    @Test
    fun `the same backup twice changes nothing the second time`() = runBlocking {
        val id = restore(backup())
        val before = snapshot(id)

        assertEquals(id, restore(backup()))

        assertEquals(before, snapshot(id))
        assertEquals(1, db.mangasQueries.getAllMangaSourceAndUrl().awaitAsList().size)
    }

    @Test
    fun `an older backup does not take reading progress back`() = runBlocking {
        val id = restore(backup())
        read(id, "/1", page = 80)
        read(id, "/2", page = 0, read = true)

        restore(backup())

        val now = chapters.await(id).associateBy { it.url }
        assertEquals(80, now.getValue("/1").lastPageRead)
        assertTrue(now.getValue("/2").read)
    }

    @Test
    fun `an older backup keeps the notes title and view settings of today`() = runBlocking {
        val id = restore(backup())
        books.update(
            MangaUpdate(id, notes = "Today", title = "New name", chapterFlags = 3L, viewerFlags = 2L),
        )
        // Reading makes the book on the phone newer than the backup.
        read(id, "/1", page = 80)

        restore(backup())

        val now = book(id)
        assertEquals("Today", now.notes)
        assertEquals("New name", now.title)
        assertEquals(3L, now.chapterFlags)
        assertEquals(2L, now.viewerFlags)
    }

    @Test
    fun `an older backup keeps the date of the cover and of the last update`() = runBlocking {
        val id = restore(backup())
        books.update(MangaUpdate(id, coverLastModified = 500L, lastUpdate = 600L))
        read(id, "/1", page = 80)

        restore(backup())

        assertEquals(500L, book(id).coverLastModified)
        assertEquals(600L, book(id).lastUpdate)
    }

    @Test
    fun `a newer backup brings its notes and an empty one leaves them`() = runBlocking {
        val id = restore(backup())

        restore(
            backup().apply {
                version = 9
                notes = "Newer"
                title = "Renamed"
            },
        )
        assertEquals("Newer", book(id).notes)
        assertEquals("Renamed", book(id).title)

        restore(
            backup().apply {
                version = 10
                notes = ""
            },
        )
        assertEquals("Newer", book(id).notes)
    }

    @Test
    fun `notes of the backup are used when there are none here`() = runBlocking {
        val id = restore(backup().apply { notes = "" })
        read(id, "/1", page = 80)

        restore(backup())

        assertEquals("From the backup", book(id).notes)
    }

    @Test
    fun `a book only seen in Browse takes the settings of the backup`() = runBlocking {
        val id = restore(
            backup().apply {
                favorite = false
                notes = ""
                version = 5
            },
        )

        restore(
            backup().apply {
                chapterFlags = 3
                dateAdded = 700L
            },
        )

        assertTrue(book(id).favorite)
        assertEquals(700L, book(id).dateAdded)
        assertEquals(3L, book(id).chapterFlags)
        assertEquals("From the backup", book(id).notes)
    }

    @Test
    fun `a book already in the library keeps the date it was added`() = runBlocking {
        val id = restore(backup().apply { dateAdded = 900L })

        restore(
            backup().apply {
                dateAdded = 700L
                version = 9
            },
        )

        assertEquals(900L, book(id).dateAdded)
    }

    @Test
    fun `an LNReader book only seen in Browse gets a date too`() = runBlocking {
        val id = restore(backup().apply { favorite = false })

        restorer.restoreExistingChapters(book(id), backup().apply { dateAdded = 700L }, emptyList())

        assertTrue(book(id).favorite)
        assertEquals(700L, book(id).dateAdded)
    }

    @Test
    fun `a chapter listed twice in the backup comes back once and its time counts once`() = runBlocking {
        val doubled = backup().apply {
            chapters = listOf(
                BackupChapter("/1", "Chapter 1", lastPageRead = 20),
                BackupChapter("/1", "Chapter 1", read = true),
            )
            history = listOf(
                BackupHistory("/1", lastRead = 2_000L, readDuration = 40_000L),
                BackupHistory("/1", lastRead = 1_000L, readDuration = 60_000L),
            )
        }

        val id = restore(doubled)
        repeat(2) { restore(doubled) }

        val chapter = chapters.await(id).single()
        assertTrue(chapter.read)
        assertEquals(20, chapter.lastPageRead)
        val history = db.historyQueries.getHistoryByMangaId(id).awaitAsList().single()
        assertEquals(100_000L, history.time_read)
        assertEquals(2_000L, history.last_read?.time)
    }

    @Test
    fun `saving a tracker again keeps its row so waiting progress still finds it`() = runBlocking {
        val id = restore(backup())
        val track = tracks.await(id).single()

        InsertTrack(TrackRepositoryImpl(db)).await(track.copy(id = 0, lastChapterRead = 9.0, title = "New"))

        assertEquals(track.copy(lastChapterRead = 9.0, title = "New"), tracks.await(id).single())
    }

    @Test
    fun `reading after a restore still makes the book newer`() = runBlocking {
        val id = restore(backup())
        restore(backup())
        val before = book(id).version

        read(id, "/1", page = 80)

        assertTrue(book(id).version > before)
    }

    private suspend fun restore(backup: BackupManga) = restorer.restore(backup, emptyList())

    private suspend fun book(id: Long): Manga = books.getMangaById(id)

    private suspend fun read(id: Long, url: String, page: Long, read: Boolean = false) {
        val chapter = chapters.await(id).first { it.url == url }
        ChapterRepositoryImpl(db).update(
            ChapterUpdate(chapter.id, read = read, lastPageRead = page),
        )
    }

    private suspend fun snapshot(id: Long) = listOf(
        book(id).copy(lastModifiedAt = 0L, favoriteModifiedAt = null),
        chapters.await(id).map { it.copy(lastModifiedAt = 0L) },
        db.historyQueries.getHistoryByMangaId(id).awaitAsList().map { it.time_read to it.last_read },
        tracks.await(id),
        db.mangasQueries.getMangaById(id).awaitAsOne().let { listOf(it.total_count, it.read_count, it.bookmark_count) },
    )

    private fun backup() = BackupManga(source = 101L, url = "/book").apply {
        title = "Book"
        favorite = true
        notes = "From the backup"
        version = 1
        chapters = listOf(
            BackupChapter("/1", "Chapter 1", lastPageRead = 20),
            BackupChapter("/2", "Chapter 2", lastPageRead = 10),
            BackupChapter("/3", "Chapter 3", read = true, bookmark = true),
        )
        history = listOf(BackupHistory("/3", lastRead = 1_000L, readDuration = 60_000L))
        tracking = listOf(BackupTracking(syncId = 2, libraryId = 5L, mediaId = 7L, lastChapterRead = 3f))
    }
}

internal suspend fun JdbcSqliteDriver.createTestDatabase(): Database {
    Database.Schema.create(this).await()
    return Database(
        driver = this,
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
    )
}
