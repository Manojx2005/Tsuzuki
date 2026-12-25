package eu.kanade.tachiyomi.ui.tsuzuki.home

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.MangaCover

class HomeScreenStateTest {
    @Test
    fun `loading and an empty library are distinct`() {
        val loading = HomeState()
        val empty = loading.copy(loading = false)
        loading.isEmpty shouldBe false
        empty.isEmpty shouldBe true
        empty.hero shouldBe null
        empty.shelf shouldBe emptyList()
    }

    @Test
    fun `a single library book fills the hero and leaves the shelf empty`() {
        val book = book(1)
        val state = HomeState(loading = false, books = listOf(book), libraryCount = 1)
        state.isEmpty shouldBe false
        state.hero shouldBe book
        state.shelf shouldBe emptyList()
        state.fromHistory shouldBe false
    }

    @Test
    fun `a populated shelf retains the model order after its hero`() {
        val books = listOf(book(3), book(1), book(2), book(4))
        val state = HomeState(loading = false, books = books, libraryCount = 4, fromHistory = true)
        state.hero shouldBe books.first()
        state.shelf shouldBe books.drop(1)
        state.fromHistory shouldBe true
    }

    private fun book(id: Long) = HomeBook(
        mangaId = id,
        chapterId = null,
        title = "Book $id",
        cover = MangaCover(id, sourceId = 2, isMangaFavorite = true, url = null, lastModified = 0),
        chapterLabel = null,
        progress = null,
        unread = 0,
        isNovel = false,
    )
}
