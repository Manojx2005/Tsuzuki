package eu.kanade.tachiyomi.ui.reader.viewer.pager

import eu.kanade.tachiyomi.tsuzuki.reader.MangaSpreadController
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class PagerViewerAdapterTest {
    private val first = chapter(id = 1)
    private val second = chapter(id = 2)

    @Test
    fun `halves set aside for the next chapter are dropped when splitting is turned off`() {
        val adapter = adapterFor(mockk<R2LPagerViewer>(relaxed = true))
        adapter.setChapters(ViewerChapters(first, null, second), forceTransition = false)
        val wide = second.pages!!.first()

        adapter.onPageSplit(wide, InsertPage(wide))
        adapter.cleanupPageSplit()
        adapter.setChapters(ViewerChapters(second, first, null), forceTransition = false)

        assertTrue(adapter.items.none { it is InsertPage })
    }

    @Test
    fun `a page of a reloaded chapter is not split into the new pages`() {
        val adapter = adapterFor(mockk<R2LPagerViewer>(relaxed = true))
        adapter.setChapters(ViewerChapters(first, null, null), forceTransition = false)
        val before = adapter.items.toList()
        val gone = ReaderPage(0).apply { chapter = first }

        adapter.onPageSplit(gone, InsertPage(gone))

        assertEquals(before, adapter.items)
    }

    /** Android's adapter class has no constructor in unit tests, so only the methods of ours run for real. */
    private fun adapterFor(viewer: PagerViewer): PagerViewerAdapter {
        val spreads = mockk<MangaSpreadController>(relaxed = true) {
            every { group(any()) } answers { firstArg() }
            every { positionOf(any(), any()) } returns -1
        }
        every { viewer.spreads } returns spreads
        every { viewer.isTabletSpreadActive } returns false
        val adapter = mockk<PagerViewerAdapter>(relaxed = true) {
            every { items } answers { callOriginal() }
            every { currentChapter } answers { callOriginal() }
            every { currentChapter = any() } answers { callOriginal() }
            every { setChapters(any(), any()) } answers { callOriginal() }
            every { onPageSplit(any(), any()) } answers { callOriginal() }
            every { cleanupPageSplit() } answers { callOriginal() }
        }
        mapOf("viewer" to viewer, "items" to mutableListOf<Any>(), "preprocessed" to emptyList<InsertPage>())
            .forEach { (name, value) ->
                PagerViewerAdapter::class.java.getDeclaredField(name).apply { isAccessible = true }.set(adapter, value)
            }
        return adapter
    }

    private fun chapter(id: Long) = ReaderChapter(Chapter.create().copy(id = id, chapterNumber = id.toDouble())).apply {
        state = ReaderChapter.State.Loaded(List(3) { ReaderPage(it).also { page -> page.chapter = this } })
    }
}
