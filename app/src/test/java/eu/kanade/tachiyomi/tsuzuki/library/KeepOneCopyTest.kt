package eu.kanade.tachiyomi.tsuzuki.library

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaWithChapterCount

class KeepOneCopyTest {

    private val library = mutableMapOf<Long, MangaWithChapterCount>()

    @Test
    fun `the most read copy of a book selected whole stays`() {
        copy(1, chapters = 900, read = 0)
        copy(2, chapters = 100, read = 40)

        kept(listOf(listOf(1, 2)), selected = setOf(1, 2)) shouldBe setOf(2L)
    }

    @Test
    fun `of unread copies the one with the most chapters stays`() {
        copy(1, chapters = 10)
        copy(2, chapters = 90)

        kept(listOf(listOf(1, 2)), selected = setOf(1, 2)) shouldBe setOf(2L)
    }

    @Test
    fun `nothing is held back while another copy is not selected`() {
        copy(1)
        copy(2)
        copy(3)

        kept(listOf(listOf(1, 2, 3)), selected = setOf(1, 2)) shouldBe emptySet()
    }

    @Test
    fun `a book in two groups that stays counts for both`() {
        copy(1)
        copy(2, read = 5)
        copy(3)

        kept(listOf(listOf(1, 2), listOf(2, 3)), selected = setOf(1, 2, 3)) shouldBe setOf(2L)
    }

    @Test
    fun `a copy that was removed in the meantime doesn't count as the one that stays`() {
        copy(1, favorite = false)
        copy(2)

        kept(listOf(listOf(1, 2)), selected = setOf(2)) shouldBe setOf(2L)
    }

    @Test
    fun `a novel is not the copy that stays while only manga are shown`() {
        copy(1)
        copy(2, chapters = 5)
        copy(3, source = NOVELS)

        kept(listOf(listOf(1, 2, 3)), selected = setOf(1, 2)) { it.manga.source != NOVELS } shouldBe setOf(2L)
    }

    @Test
    fun `a book that is in no group stays, as after a scan that failed`() {
        copy(1)
        copy(2)
        copy(3)

        kept(emptyList(), selected = setOf(1, 2)) shouldBe setOf(1L, 2L)
        kept(listOf(listOf(1, 2)), selected = setOf(1, 3)) shouldBe setOf(3L)
    }

    private fun kept(
        groups: List<List<Long>>,
        selected: Set<Long>,
        counts: (MangaWithChapterCount) -> Boolean = { true },
    ) = runBlocking { copiesToKeepNow(groups, selected, { ids -> ids.mapNotNull(library::get) }, counts) }

    private fun copy(id: Long, chapters: Long = 1, read: Long = 0, source: Long = 1, favorite: Boolean = true) {
        library[id] = MangaWithChapterCount(
            manga = Manga.create().copy(id = id, source = source, favorite = favorite),
            chapterCount = chapters,
            readCount = read,
        )
    }

    private companion object {
        const val NOVELS = 7L
    }
}
