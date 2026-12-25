package eu.kanade.tachiyomi.tsuzuki.library

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.interactor.GetCategories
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

    @Test
    fun `a shelf made while a source is open is offered there`() = runTest {
        val default = shelf(Category.UNCATEGORIZED_ID, Category.CONTENT_TYPE_ALL)
        val first = shelf(1, Category.CONTENT_TYPE_ALL)
        val added = shelf(2, Category.CONTENT_TYPE_ALL)
        val categories = mockk<GetCategories> {
            every { subscribe() } returns flowOf(listOf(default, first), listOf(default, first, added))
        }

        categories.userShelves().toList() shouldBe listOf(listOf(first), listOf(first, added))
    }

    private fun shelf(id: Long, contentType: Int) =
        Category(id = id, name = "Shelf $id", order = id, flags = 0, contentType = contentType)
}
