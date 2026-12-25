package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WebtoonRecyclerViewTest {

    @Test
    fun `turning zooming out off gives a zoomed out strip its height back`() {
        val size = mockk<ViewGroup.LayoutParams>().apply { height = 2000 }
        val strip = mockk<WebtoonRecyclerView>(relaxed = true) {
            every { layoutParams } returns size
            every { zoomOutDisabled = any() } answers { callOriginal() }
        }
        WebtoonRecyclerView::class.java.getDeclaredField("currentScale").apply { isAccessible = true }.set(strip, 0.5f)

        strip.zoomOutDisabled = true

        assertEquals(MATCH_PARENT, size.height)
        verify { strip.requestLayout() }
    }
}
