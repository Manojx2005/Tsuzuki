package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import androidx.recyclerview.widget.WebtoonLayoutManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.junit.jupiter.api.Test

/** Android's views have no constructor in unit tests, so only the methods under test run for real. */
class WebtoonViewerTest {
    private val viewer = mockk<WebtoonViewer>(relaxed = true)

    @Test
    fun `a changed setting reaches every page that is still bound`() {
        val adapter = mockk<WebtoonAdapter>(relaxed = true) { every { itemCount } returns 40 }
        val layout = mockk<WebtoonLayoutManager>(relaxed = true) {
            every { findLastEndVisibleItemPosition() } returns 20
        }
        set("adapter", adapter)
        set("layoutManager", layout)
        every { viewer["refreshAdapter"]() } answers { callOriginal() }

        WebtoonViewer::class.java.getDeclaredMethod("refreshAdapter").apply { isAccessible = true }.invoke(viewer)

        verify { adapter.notifyItemRangeChanged(0, 40) }
    }

    @Test
    fun `leaving lets go of the pages, which wait for the chapter`() {
        val recycler = mockk<WebtoonRecyclerView>(relaxed = true)
        set("recycler", recycler)
        set("scope", CoroutineScope(Job()))
        every { viewer.recycler } returns recycler
        every { viewer.destroy() } answers { callOriginal() }

        viewer.destroy()

        verify { recycler.adapter = null }
    }

    private fun set(field: String, value: Any) {
        WebtoonViewer::class.java.getDeclaredField(field).apply { isAccessible = true }.set(viewer, value)
    }
}
