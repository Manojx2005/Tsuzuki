package eu.kanade.tachiyomi.data.backup.restore

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.backup.restore.restorers.CategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.createTestDatabase
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupCategory
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupEntry
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupEpisode
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupHistory
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.data.Database
import tachiyomi.data.anime.AnimeCategoryRepositoryImpl
import tachiyomi.data.anime.AnimeHistoryRepositoryImpl
import tachiyomi.data.anime.AnimeRepositoryImpl
import tachiyomi.data.anime.EpisodeRepositoryImpl
import tachiyomi.data.category.CategoryRepositoryImpl
import tachiyomi.data.chapter.ChapterRepositoryImpl
import tachiyomi.data.manga.MangaRepositoryImpl
import tachiyomi.data.track.TrackRepositoryImpl
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.interactor.InsertTrack
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Restores a whole file with books and shows into a real database. */
class WholeRestoreTest {

    @TempDir
    lateinit var directory: File

    private val drivers = mutableListOf<JdbcSqliteDriver>()

    @BeforeEach
    fun setUp() {
        mockkObject(TsuzukiAnime)
        every { TsuzukiAnime.inBackups } returns true
    }

    @AfterEach
    fun tearDown() {
        unmockkObject(TsuzukiAnime)
        drivers.forEach { it.close() }
    }

    @Test
    fun `everything but the damaged book and show is restored and both are counted`() = runBlocking {
        val db = database()

        val errors = restore(db)

        assertEquals(2, errors)
        val books = books(db)
        assertEquals(BOOKS, books.size)
        assertEquals(
            Book("/3", "Note 3", listOf("Reading"), listOf(true to 0L, false to 7L), listOf(9_000L), listOf(1.0)),
            books[3],
        )
        val shows = shows(db)
        assertEquals(SHOWS, shows.size)
        assertEquals(Show("/2", listOf("Weekly"), listOf(true to 0L, false to 90L), listOf(45L)), shows[2])
    }

    @Test
    fun `the same file twice doubles nothing`() = runBlocking {
        val db = database()
        restore(db)
        val books = books(db)
        val shows = shows(db)

        assertEquals(2, restore(db))

        assertEquals(books, books(db))
        assertEquals(shows, shows(db))
        assertEquals(1, CategoryRepositoryImpl(db).getAll().count { it.name == "Reading" })
        assertEquals(1, AnimeCategoryRepositoryImpl(db).awaitAll().count { it.name == "Weekly" })
    }

    @Test
    fun `a restore stopped halfway is completed by the next one`() = runBlocking {
        val whole = database().also { restore(it) }
        val db = database()

        var stopped: Job? = null
        stopped = launch(start = CoroutineStart.LAZY) { restore(db, onProgress = { stopped?.cancel() }) }
        stopped.start()
        stopped.join()
        assertTrue(stopped.isCancelled)
        assertTrue(books(db).size in 1 until BOOKS, "${books(db).size} books after the stop")

        restore(db)

        assertEquals(books(whole), books(db))
        assertEquals(shows(whole), shows(db))
    }

    @Test
    fun `an LNReader book is kept when a damaged one has the same name in the file`() = runBlocking {
        val db = database()
        val zip = File(directory, "lnreader.zip")
        ZipOutputStream(zip.outputStream()).use { out ->
            out.entry("NovelAndChapters/1.json", "{\"name\":")
            out.entry("NovelAndChapters/2.json", lnReaderBook("/good", "Good"))
        }
        // Java refuses to write two entries with one name, other apps do not.
        zip.writeBytes(zip.readBytes().replace("NovelAndChapters/1.json", "NovelAndChapters/2.json"))
        val uri = mockk<Uri>()

        val result = LNReaderBackupImporter(
            context = context(uri, zip),
            jsPluginManager = mockk {
                every { installedPlugins } returns
                    kotlinx.coroutines.flow.MutableStateFlow(emptyList())
            },
            categoriesRestorer = mockk(),
            mangaRestorer = mangaRestorer(db),
            getMangaByUrlAndSourceId = GetMangaByUrlAndSourceId(MangaRepositoryImpl(db)),
            stubSourceRepository = mockk(),
            sourceManager = mockk(),
            downloadProvider = mockk(),
            coverCache = mockk(),
        ).import(
            uri,
            LNReaderBackupImporter.ImportOptions(
                restoreCategories = false,
                restorePlugins = false,
                restoreDownloadedChapters = false,
                restoreCovers = false,
            ),
        )

        assertEquals(1, result.novelCount)
        assertEquals(1, result.errorCount)
        assertEquals(listOf("/good"), books(db).map { it.url })
    }

    private data class Book(
        val url: String,
        val notes: String,
        val categories: List<String>,
        val progress: List<Pair<Boolean, Long>>,
        val readTimes: List<Long>,
        val tracked: List<Double>,
    )

    private data class Show(
        val url: String,
        val shelves: List<String>,
        val progress: List<Pair<Boolean, Long>>,
        val watchTimes: List<Long>,
    )

    private suspend fun books(db: Database): List<Book> = db.mangasQueries.getAllMangaSourceAndUrl().awaitAsList()
        .map { MangaRepositoryImpl(db).getMangaByUrlAndSourceId(it.url, it.source)!! }
        .sortedBy { it.id }
        .map { book ->
            Book(
                url = book.url,
                notes = book.notes,
                categories = CategoryRepositoryImpl(db).getCategoriesByMangaId(book.id).map { it.name },
                progress = GetChaptersByMangaId(ChapterRepositoryImpl(db)).await(book.id)
                    .sortedBy { it.url }.map { it.read to it.lastPageRead },
                readTimes = db.historyQueries.getHistoryByMangaId(book.id).awaitAsList().map { it.time_read },
                tracked = GetTracks(TrackRepositoryImpl(db)).await(book.id).map { it.lastChapterRead },
            )
        }

    private suspend fun shows(db: Database): List<Show> {
        val animes = AnimeRepositoryImpl(db)
        return db.animesQueries.getBackupIds(0, 200).awaitAsList().mapNotNull { animes.awaitById(it) }.map { show ->
            val episodes = EpisodeRepositoryImpl(db).awaitByAnimeId(show.id).sortedBy { it.url }
            Show(
                url = show.url,
                shelves = AnimeCategoryRepositoryImpl(db).awaitByAnimeId(show.id).map { it.name },
                progress = episodes.map { it.seen to it.lastSecondSeen },
                watchTimes = episodes.mapNotNull {
                    AnimeHistoryRepositoryImpl(db).awaitByEpisodeId(it.id)?.timeWatched
                },
            )
        }
    }

    private suspend fun database() = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also {
        drivers += it
    }.createTestDatabase()

    /** Restores the file of [backup] and returns how many errors the message at the end counts. */
    private suspend fun restore(db: Database, onProgress: () -> Unit = {}): Int {
        val uri = mockk<Uri>()
        val file = File(directory, "backup.tachibk").apply { if (!exists()) writeBytes(backup()) }
        var errors = -1
        val notifier = mockk<BackupNotifier>(relaxed = true)
        every { notifier.showRestoreProgress(any(), any(), any(), any()) } answers {
            if (secondArg<Int>() >= STOP_AT) onProgress()
            mockk(relaxed = true)
        }
        every { notifier.showRestoreComplete(any(), any(), any(), any(), any()) } answers { errors = secondArg() }
        val getCategories = GetCategories(CategoryRepositoryImpl(db))
        BackupRestorer(
            context = context(uri, file),
            notifier = notifier,
            isSync = false,
            database = db,
            categoriesRestorer = CategoriesRestorer(db, getCategories, mockk(relaxed = true)),
            preferenceRestorer = mockk(),
            extensionStoreRestorer = mockk(),
            mangaRestorer = mangaRestorer(db),
            parser = ProtoBuf,
            getLibraryManga = mockk(relaxed = true),
            sourceManager = mockk(),
            stubSourceRepository = mockk(),
        ).restore(uri, RestoreOptions(appSettings = false, extensionStores = false, sourceSettings = false))
        verify(exactly = 1) { notifier.showRestoreComplete(any(), any(), any(), any(), false) }
        return errors
    }

    private fun mangaRestorer(db: Database): MangaRestorer {
        val chapters = GetChaptersByMangaId(ChapterRepositoryImpl(db))
        return MangaRestorer(
            database = db,
            getCategories = GetCategories(CategoryRepositoryImpl(db)),
            getMangaByUrlAndSourceId = GetMangaByUrlAndSourceId(MangaRepositoryImpl(db)),
            getChaptersByMangaId = chapters,
            updateManga = mockk(relaxed = true),
            getTracks = GetTracks(TrackRepositoryImpl(db)),
            insertTrack = InsertTrack(TrackRepositoryImpl(db)),
            fetchInterval = FetchInterval(chapters),
        )
    }

    private fun backup(): ByteArray {
        val bytes = ByteArrayOutputStream()
        fun field(number: Int, content: ByteArray) {
            bytes.varint((number shl 3) or 2)
            bytes.varint(content.size)
            bytes.write(content)
        }
        fun <T> field(number: Int, serializer: SerializationStrategy<T>, value: T) =
            field(number, ProtoBuf.encodeToByteArray(serializer, value))

        repeat(BOOKS) { index ->
            if (index == BOOKS / 2) field(1, DAMAGED)
            field(1, BackupManga.serializer(), book(index))
        }
        field(2, BackupCategory.serializer(), BackupCategory("Reading", order = 1, id = 1))
        repeat(SHOWS) { index ->
            if (index == SHOWS / 2) field(8000, DAMAGED)
            field(8000, AnimeBackupEntry.serializer(), show(index))
        }
        field(8001, AnimeBackupCategory.serializer(), AnimeBackupCategory(name = "Weekly", order = 1, id = 4))
        return ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes.toByteArray()) } }
            .toByteArray()
    }

    private fun book(index: Int) = BackupManga(SOURCE, "/$index", title = "Book $index").apply {
        notes = "Note $index"
        categories = listOf(1)
        chapters = listOf(
            BackupChapter("/a", "Chapter 1", read = true),
            BackupChapter("/b", "Chapter 2", lastPageRead = 7),
        )
        history = listOf(BackupHistory("/a", lastRead = 1_000, readDuration = 9_000))
        tracking = listOf(BackupTracking(syncId = 2, libraryId = 5, mediaId = 7, lastChapterRead = 1f))
    }

    private fun show(index: Int) = AnimeBackupEntry(
        source = SOURCE,
        url = "/$index",
        title = "Show $index",
        categories = listOf(4),
        episodes = listOf(
            AnimeBackupEpisode("/a", "Episode 1", seen = true),
            AnimeBackupEpisode("/b", "Episode 2", resumeSeconds = 90, durationSeconds = 1_200),
        ),
        history = listOf(AnimeBackupHistory("/a", lastSeen = 1_000, watchSeconds = 45)),
    )

    private fun lnReaderBook(path: String, name: String) = Json.encodeToString(
        LNReaderBackupImporter.LNNovel.serializer(),
        LNReaderBackupImporter.LNNovel(
            id = 1,
            path = path,
            pluginId = "local",
            name = name,
            isLocal = 1,
            inLibrary = 1,
        ),
    )

    private fun context(uri: Uri, file: File): Context {
        val resolver = mockk<ContentResolver> { every { openInputStream(uri) } answers { file.inputStream() } }
        return mockk(relaxed = true) {
            every { contentResolver } returns resolver
            every { cacheDir } returns directory
        }
    }

    private fun ZipOutputStream.entry(name: String, json: String) {
        putNextEntry(ZipEntry(name))
        write(json.toByteArray())
        closeEntry()
    }

    private fun ByteArray.replace(old: String, new: String): ByteArray =
        String(this, Charsets.ISO_8859_1).replace(old, new).toByteArray(Charsets.ISO_8859_1)

    private fun ByteArrayOutputStream.varint(value: Int) {
        var rest = value
        while (rest >= 128) {
            write((rest and 127) or 128)
            rest = rest ushr 7
        }
        write(rest)
    }

    private companion object {
        const val SOURCE = 101L
        const val BOOKS = 60
        const val SHOWS = 5
        const val STOP_AT = 25
        val DAMAGED = byteArrayOf(0x12, 0x08, 0x41)
    }
}
