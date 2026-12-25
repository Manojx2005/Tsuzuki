package eu.kanade.tachiyomi.tsuzuki.migration

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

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

    private fun book(id: Long, source: Long) =
        Manga.create().copy(id = id, source = source, favorite = true, url = "/book/$id")

    private companion object {
        const val OLD = 10L
        const val TARGET = 20L
    }
}
