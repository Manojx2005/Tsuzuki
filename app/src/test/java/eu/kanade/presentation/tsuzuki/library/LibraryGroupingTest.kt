package eu.kanade.presentation.tsuzuki.library

import eu.kanade.tachiyomi.ui.library.LibraryItem
import eu.kanade.tachiyomi.ui.library.LibrarySearchSpec
import eu.kanade.tachiyomi.ui.library.LibraryViewModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga

class LibraryGroupingTest {
    @Test
    fun `five thousand books preserve shelf order membership and filtered counts`() {
        val shelves = (1L..30L).map { Category(it, "Shelf $it", it, flags = 0) }
        val items = (1L..5000L).map { id ->
            LibraryItem(
                libraryManga = LibraryManga(
                    manga = Manga.create().copy(id = id, title = "Book $id"),
                    categories = listOf((id - 1) % 30 + 1),
                    totalChapters = 100,
                    readCount = (id * 7) % 100,
                    bookmarkCount = 0,
                    latestUpload = 0,
                    chapterFetchedAt = 0,
                    lastRead = 0,
                ),
            )
        }
        val allGroups = items.groupLibraryItems(shelves, showSystemCategory = true)
        assertEquals(shelves, allGroups.keys.toList())
        assertEquals(5000, allGroups.values.sumOf { it.size })

        val query = LibrarySearchSpec.parse("title:Book 1", useRegex = false, searchByUrl = false)
        val filtered = items.filter { it.matches(query) }
        val groups = filtered.groupLibraryItems(shelves, showSystemCategory = true)
        val state = LibraryViewModel.State(
            libraryData = LibraryViewModel.LibraryData(favorites = filtered),
            groupedFavorites = groups,
        )
        assertEquals(1111, groups.values.sumOf { it.size })
        for (shelf in shelves) {
            val expected = filtered.filter { shelf.id in it.libraryManga.categories }
            assertEquals(expected, state.getItemsForCategory(shelf))
            assertEquals(expected.size, state.getItemCountForCategory(shelf, showAlways = true))
        }
    }

    @Test
    fun `a search shows the matches of every category once on one page`() {
        val system = Category(0, "", 0, flags = 0)
        val shelves = listOf(system, Category(1, "Reading", 1, flags = 0), Category(2, "Later", 2, flags = 68))
        val items = listOf(book(1, listOf(1)), book(2, listOf(1, 2)), book(3, listOf(2)), book(4, listOf(0)))

        val groups = items.groupAllMatches(shelves, showSystemCategory = true, open = shelves[2])
        val page = groups.keys.single()
        assertTrue(page.isAllMatches)
        assertEquals(68, page.flags)
        assertEquals(listOf(1L, 2L, 3L, 4L), groups.values.single())
        assertEquals(emptyMap<Category, List<Long>>(), items.groupAllMatches(emptyList(), true, null))
    }

    @Test
    fun `the open category is kept during a search`() {
        val shelves = listOf(Category(1, "Reading", 1, flags = 0), Category(2, "Later", 2, flags = 0))
        val items = listOf(book(1, listOf(1)), book(2, listOf(2)))
        val data = LibraryViewModel.LibraryData(categories = shelves, favorites = items)
        val state = LibraryViewModel.State(
            libraryData = data,
            activeCategoryIndex = 1,
            groupedFavorites = items.groupAllMatches(shelves, showSystemCategory = false, open = shelves[1]),
        )
        assertTrue(state.showsAllMatches)
        assertEquals(0, state.coercedActiveCategoryIndex)
        assertEquals(items, state.pageItems)
        assertEquals(shelves[1], state.activeCategory)
        assertEquals(shelves, state.shownCategories)

        val after = state.copy(groupedFavorites = items.groupLibraryItems(shelves, showSystemCategory = false))
        assertEquals(1, after.coercedActiveCategoryIndex)
        assertEquals(listOf(items[1]), after.pageItems)
    }

    private fun book(id: Long, categories: List<Long>) = LibraryItem(
        libraryManga = LibraryManga(
            manga = Manga.create().copy(id = id, title = "Book $id"),
            categories = categories,
            totalChapters = 1,
            readCount = 0,
            bookmarkCount = 0,
            latestUpload = 0,
            chapterFetchedAt = 0,
            lastRead = 0,
        ),
    )
}
