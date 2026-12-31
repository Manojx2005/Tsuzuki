package eu.kanade.tachiyomi.tsuzuki.download

import android.text.TextUtils
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.CatalogueSource
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class UnfinishedDownloadsTest {

    @TempDir
    lateinit var downloads: File

    private val site = mockk<CatalogueSource> { every { id } returns 1L }
    private var queue = emptyList<Download>()
    private val newNames = mutableMapOf<Long, DownloadNames>()

    private val unfinished = UnfinishedDownloads(
        queue = { queue },
        findMangaDir = { _, title -> File(downloads, title).takeIf { it.isDirectory }?.let { UniFile.fromFile(it) } },
        chapterDirName = { it.chapterName },
        currentNames = { newNames[it.chapterId] ?: it.currentNames(null, null) },
    )

    @BeforeEach
    fun setUp() {
        mockkStatic(TextUtils::class)
        every { TextUtils.isEmpty(any()) } answers { firstArg<CharSequence?>().isNullOrEmpty() }
    }

    @AfterEach
    fun tearDown() = unmockkStatic(TextUtils::class)

    @Test
    fun `a canceled chapter leaves nothing behind and the others stay`() = runTest {
        saved(
            "Book/Chapter 1_tmp/001.jpg",
            "Book/Chapter 1.cbz_tmp",
            "Book/Chapter 2_tmp/001.jpg",
            "Book/Chapter 1/001.jpg",
        )

        unfinished.delete(listOf(chapter(1)), stopping = null)

        left() shouldBe setOf("Book/Chapter 2_tmp/001.jpg", "Book/Chapter 1/001.jpg")
    }

    @Test
    fun `a chapter that already has its real name is finished and its leftovers go`() {
        saved(
            "Book/A.cbz",
            "Book/A_tmp/001.jpg",
            "Book/B.zip",
            "Book/B.zip_tmp",
            "Book/C/001.jpg",
            "Book/D_tmp/001.jpg",
        )
        val book = UniFile.fromFile(File(downloads, "Book"))!!

        listOf("A", "B", "C", "D").map { unfinished.isFinished(book, it) } shouldBe listOf(true, true, true, false)

        left() shouldBe setOf("Book/A.cbz", "Book/B.zip", "Book/C/001.jpg", "Book/D_tmp/001.jpg")
    }

    @Test
    fun `an empty folder is not a finished chapter`() {
        val folder = File(downloads, "Book/A").apply { mkdirs() }

        unfinished.isFinished(UniFile.fromFile(File(downloads, "Book"))!!, "A") shouldBe false

        folder.exists() shouldBe false
    }

    @Test
    fun `it waits until the stopped job wrote its last page`() = runTest {
        saved("Book/Chapter 1_tmp/001.jpg")
        val stopping = Job()

        val deleting = launch { unfinished.delete(listOf(chapter(1)), stopping) }
        runCurrent()
        saved("Book/Chapter 1_tmp/002.jpg")
        deleting.isActive shouldBe true

        stopping.complete()
        deleting.join()
        left() shouldBe emptySet()
    }

    @Test
    fun `a chapter that was queued again in the meantime keeps its pages`() = runTest {
        saved("Book/Chapter 1_tmp/001.jpg")
        queue = listOf(chapter(1))

        unfinished.delete(listOf(chapter(1)), stopping = null)

        left() shouldBe setOf("Book/Chapter 1_tmp/001.jpg")
    }

    @Test
    fun `it is found under the names from before and after a rename`() = runTest {
        saved("Book/Chapter 1_tmp/001.jpg", "New title/Chapter 2 - Named_tmp/001.jpg")
        listOf(1L, 2L).forEach { newNames[it] = DownloadNames("New title", "Chapter $it - Named", null, "/$it") }

        unfinished.delete(listOf(chapter(1), chapter(2)), stopping = null)

        left() shouldBe emptySet()
    }

    private fun chapter(id: Long) =
        Download(site, mangaId = 1, "Book", chapterId = id, "Chapter $id", "/$id", null, 0, id.toDouble())

    private fun saved(vararg paths: String) = paths.forEach {
        File(downloads, it).apply { parentFile!!.mkdirs() }.writeText("page")
    }

    private fun left() = downloads.walk().filter { it.isFile }
        .mapTo(HashSet()) { it.relativeTo(downloads).invariantSeparatorsPath }
}
