package eu.kanade.tachiyomi.ui.reader.viewer

import android.view.View
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Test

class ReaderPageImageViewTest {

    @Test
    fun `a page chosen while its picture still decodes reports the failure once`() {
        val listener = slot<SubsamplingScaleImageView.OnImageEventListener>()
        val picture = mockk<SubsamplingScaleImageView>(relaxed = true) {
            every { isReady } returns false
            every { setOnImageEventListener(capture(listener)) } returns Unit
        }
        val page = pageShowing(picture)
        every { page.onPageSelected(any()) } answers { callOriginal() }
        val broken = Exception("cut off")

        page.onPageSelected(forward = true)
        listener.captured.onImageLoadError(broken)

        verify(exactly = 1) { page.onImageLoadError(broken) }
    }

    private fun pageShowing(picture: View): ReaderPageImageView {
        val page = mockk<ReaderPageImageView>(relaxed = true)
        ReaderPageImageView::class.java.getDeclaredField("pageView").apply { isAccessible = true }.set(page, picture)
        return page
    }
}
