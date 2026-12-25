package eu.kanade.tachiyomi.data.backup.restore

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.core.common.i18n.stringResource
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
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.domain.manga.interactor.GetMangaByUrlAndSourceId
import java.io.File
import java.io.OutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class LargeImportTest {
    @TempDir
    lateinit var directory: File

    @BeforeEach
    fun setUp() {
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { any<Context>().stringResource(any<StringResource>()) } returns "text"
        every { any<Context>().stringResource(any<StringResource>(), *anyVararg()) } returns "text"
    }

    @AfterEach
    fun tearDown() = unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")

    @Test
    fun `large LNReader import skips malformed entries and reads off the caller thread`() = runBlocking {
        val zip = File(directory, "synthetic-lnreader.zip")
        ZipOutputStream(zip.outputStream().buffered()).use { out ->
            repeat(BOOKS) { index ->
                if (index == BOOKS / 2) out.entry("NovelAndChapters/broken.json", "{")
                val novel = LNReaderBackupImporter.LNNovel(
                    id = index,
                    path = "/book/$index",
                    pluginId = "local",
                    name = "Synthetic $index",
                    isLocal = 1,
                    inLibrary = 1,
                    chapters = List(CHAPTERS) { chapter ->
                        LNReaderBackupImporter.LNChapter(chapter, index, "/chapter/$chapter", "Chapter $chapter")
                    },
                )
                val json = Json.encodeToString(LNReaderBackupImporter.LNNovel.serializer(), novel)
                out.entry("NovelAndChapters/$index.json", json)
            }
        }
        var books = 0
        var chapters = 0
        val readThreads = mutableSetOf<Thread>()
        val uri = mockk<Uri>()
        val restorer = mockk<MangaRestorer>()
        coEvery { restorer.restore(any(), any()) } coAnswers {
            val book = firstArg<BackupManga>()
            assertEquals("/book/$books", book.url)
            chapters += book.chapters.size
            (++books).toLong()
        }
        val importer = LNReaderBackupImporter(
            context = context(uri, zip) { readThreads += Thread.currentThread() },
            jsPluginManager = mockk { every { installedPlugins } returns MutableStateFlow(emptyList()) },
            categoriesRestorer = mockk(),
            mangaRestorer = restorer,
            getMangaByUrlAndSourceId = mockk { coEvery { await(any(), any()) } returns null },
            stubSourceRepository = mockk(),
            sourceManager = mockk(),
            downloadProvider = mockk(),
            coverCache = mockk(),
        )
        val caller = Thread.currentThread()
        val result = importer.import(
            uri,
            LNReaderBackupImporter.ImportOptions(
                restoreCategories = false,
                restorePlugins = false,
                restoreDownloadedChapters = false,
                restoreCovers = false,
            ),
        )
        assertEquals(BOOKS, books)
        assertEquals(BOOKS * CHAPTERS, chapters)
        assertEquals(BOOKS, result.novelCount)
        assertEquals(0, result.skippedCount)
        assertTrue(readThreads.isNotEmpty())
        assertTrue(caller !in readThreads)
        assertEquals(1, result.errorCount)
    }

    @Test
    fun `large native backup keeps later books after a malformed book payload`() = runBlocking {
        val file = File(directory, "synthetic.tachibk")
        GZIPOutputStream(file.outputStream().buffered()).use { gzip ->
            repeat(BOOKS) { index ->
                if (index == BOOKS / 2) gzip.bookField(byteArrayOf(0x12, 0x08, 0x41))
                gzip.bookField(ProtoBuf.encodeToByteArray(BackupManga.serializer(), book(index)))
            }
        }
        var books = 0
        var chapters = 0
        val restorer = mockk<MangaRestorer>()
        coEvery { restorer.restore(any(), any()) } coAnswers {
            val book = firstArg<BackupManga>()
            assertEquals("/book/$books", book.url)
            chapters += book.chapters.size
            (++books).toLong()
        }
        val uri = mockk<Uri>()
        val notifier = mockk<BackupNotifier>(relaxed = true)
        BackupRestorer(
            context = context(uri, file),
            notifier = notifier,
            isSync = false,
            database = mockk(),
            categoriesRestorer = mockk(),
            preferenceRestorer = mockk(),
            extensionStoreRestorer = mockk(),
            mangaRestorer = restorer,
            parser = ProtoBuf,
            getLibraryManga = mockk(relaxed = true),
            sourceManager = mockk(),
            stubSourceRepository = mockk(),
        ).restore(
            uri,
            RestoreOptions(
                categories = false,
                appSettings = false,
                extensionStores = false,
                sourceSettings = false,
                includeAnime = false,
            ),
        )
        assertEquals(BOOKS, books)
        assertEquals(BOOKS * CHAPTERS, chapters)
        verify { notifier.showRestoreComplete(any(), 1, any(), any(), false) }
    }

    @Test
    fun `cancelling a restore rolls back the current book and keeps the completed book`() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            Database.Schema.create(driver).await()
            val db = Database(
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
            )
            val getBook = GetMangaByUrlAndSourceId(MangaRepositoryImpl(db))
            val chapters = GetChaptersByMangaId(ChapterRepositoryImpl(db))
            var restored = 0
            val halfway = CompletableDeferred<Unit>()
            val restorer = MangaRestorer(
                database = db,
                getCategories = mockk { coEvery { await() } returns emptyList() },
                getMangaByUrlAndSourceId = getBook,
                getChaptersByMangaId = chapters,
                updateManga = mockk(relaxed = true),
                getTracks = mockk {
                    coEvery { await(any()) } coAnswers {
                        if (restored++ == 1) {
                            halfway.complete(Unit)
                            awaitCancellation()
                        }
                        emptyList()
                    }
                },
                insertTrack = mockk(),
                fetchInterval = FetchInterval(chapters),
            )
            val first = restorer.restore(book(0), emptyList())
            val second = launch { restorer.restore(book(1), emptyList()) }
            halfway.await()
            second.cancelAndJoin()
            assertNotNull(getBook.await("/book/0", SOURCE))
            assertEquals(CHAPTERS, chapters.await(first).size)
            assertNull(getBook.await("/book/1", SOURCE))
        }
    }

    private fun book(index: Int) = BackupManga(SOURCE, "/book/$index").apply {
        title = "Synthetic $index"
        chapters = List(CHAPTERS) { BackupChapter("/chapter/$it", "Chapter $it") }
    }

    private fun context(uri: Uri, file: File, onRead: () -> Unit = {}): Context {
        val resolver = mockk<ContentResolver> {
            every { openInputStream(uri) } answers {
                onRead()
                file.inputStream()
            }
        }
        return mockk {
            every { contentResolver } returns resolver
            every { cacheDir } returns directory
        }
    }

    private fun ZipOutputStream.entry(name: String, json: String) {
        putNextEntry(ZipEntry(name))
        write(json.toByteArray())
        closeEntry()
    }

    private fun OutputStream.bookField(bytes: ByteArray) {
        write(10)
        var size = bytes.size
        while (size >= 128) {
            write((size and 127) or 128)
            size = size ushr 7
        }
        write(size)
        write(bytes)
    }

    private companion object {
        const val BOOKS = 3_000
        const val CHAPTERS = 100
        const val SOURCE = 101L
    }
}
