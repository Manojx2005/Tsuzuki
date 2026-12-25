package eu.kanade.tachiyomi.tsuzuki.migration

import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.CatalogueSource
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate

class QuickMigrationTest {

    @Test
    fun `books moved before the job was stopped are not taken for skipped ones`() {
        val moved = book(id = 1, source = TARGET)
        val waiting = book(id = 2, source = OLD)
        val removedMeanwhile = book(id = 3, source = OLD).copy(favorite = false)

        val selection = splitQuickMigration(listOf(moved, waiting, removedMeanwhile), OLD, TARGET)

        selection.waiting shouldBe listOf(waiting)
        selection.moved shouldBe listOf(moved)
    }

    @Test
    fun `books whose files were moved are written when the job is cancelled`() = runTest {
        val written = mutableListOf<Long>()
        val changes = PendingSourceChanges(chunkSize = 2) { chunk ->
            yield()
            written += chunk.map { it.id }
        }

        val job = launch {
            try {
                (1L..3L).forEach { changes.add(MangaUpdate(id = it, source = TARGET)) }
                awaitCancellation()
            } finally {
                changes.flush()
            }
        }
        runCurrent()
        written shouldBe listOf(1L, 2L)

        job.cancelAndJoin()
        written shouldBe listOf(1L, 2L, 3L)
    }

    @Test
    fun `waiting chapters follow their book, or stay when it does not move`() {
        val finished = download(mangaId = 1, chapterId = 12)
        val queue = listOf(
            download(mangaId = 1, chapterId = 11),
            finished,
            download(mangaId = 2, chapterId = 21),
            download(mangaId = 3, chapterId = 31),
        )
        val back = mutableListOf<Download>()
        val waiting = WaitingDownloads(queue = { queue }, putBack = { back += it })

        waiting.remember(1)
        waiting.remember(2)
        finished.status = Download.State.DOWNLOADED
        waiting.moved(listOf(1), newSource)
        back.map { it.chapterId to it.source } shouldBe listOf(11L to newSource)

        waiting.restoreRest()
        waiting.restoreRest()
        back.map { it.chapterId to it.source } shouldBe listOf(11L to newSource, 21L to oldSource)
    }

    @Test
    fun `waiting chapters are left out when the new source can't download`() {
        val back = mutableListOf<Download>()
        val waiting = WaitingDownloads({ listOf(download(mangaId = 1, chapterId = 11)) }, { back += it })

        waiting.remember(1)
        waiting.moved(listOf(1), source = null)
        waiting.restoreRest()

        back shouldBe emptyList()
    }

    private val oldSource = mockk<CatalogueSource>()
    private val newSource = mockk<CatalogueSource>()

    private fun download(mangaId: Long, chapterId: Long) = Download(
        source = oldSource,
        mangaId = mangaId,
        mangaTitle = "Book",
        chapterId = chapterId,
        chapterName = "Chapter",
        chapterUrl = "/$chapterId",
        chapterScanlator = null,
        chapterDateUpload = 0,
        chapterNumber = 1.0,
    )

    private fun book(id: Long, source: Long) =
        Manga.create().copy(id = id, source = source, favorite = true, url = "/book/$id")

    private companion object {
        const val OLD = 10L
        const val TARGET = 20L
    }
}
