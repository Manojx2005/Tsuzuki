package eu.kanade.tachiyomi.ui.reader.viewer

import android.view.View
import coil3.request.Disposable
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

    @Test
    fun `a reused view stops decoding the picture of its last page`() {
        val decoding = mockk<Disposable>(relaxed = true)
        val page = pageShowing(mockk<SubsamplingScaleImageView>(relaxed = true))
        ReaderPageImageView::class.java.getDeclaredField("decoding").apply { isAccessible = true }.set(page, decoding)
        every { page.recycle() } answers { callOriginal() }
        every { page["cancelDecoding"]() } answers { callOriginal() }

        page.recycle()
        page.recycle()

        verify(exactly = 1) { decoding.dispose() }
    }

    private fun pageShowing(picture: View): ReaderPageImageView {
        val page = mockk<ReaderPageImageView>(relaxed = true)
        ReaderPageImageView::class.java.getDeclaredField("pageView").apply { isAccessible = true }.set(page, picture)
        return page
    }
}
