package eu.kanade.tachiyomi.tsuzuki.migration

import io.kotest.matchers.shouldBe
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

    private fun book(id: Long, source: Long) =
        Manga.create().copy(id = id, source = source, favorite = true, url = "/book/$id")

    private companion object {
        const val OLD = 10L
        const val TARGET = 20L
    }
}
