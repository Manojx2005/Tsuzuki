package eu.kanade.tachiyomi.tsuzuki.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category

class ShelvesForBookTest {

    @Test
    fun `a book is only offered shelves of its own kind`() {
        val everything = shelf(1, Category.CONTENT_TYPE_ALL)
        val manga = shelf(2, Category.CONTENT_TYPE_MANGA)
        val novels = shelf(3, Category.CONTENT_TYPE_NOVEL)
        val shelves = listOf(everything, manga, novels)

        shelves.forBook(isNovel = true) shouldBe listOf(everything, novels)
        shelves.forBook(isNovel = false) shouldBe listOf(everything, manga)
    }

    private fun shelf(id: Long, contentType: Int) =
        Category(id = id, name = "Shelf $id", order = id, flags = 0, contentType = contentType)
}
