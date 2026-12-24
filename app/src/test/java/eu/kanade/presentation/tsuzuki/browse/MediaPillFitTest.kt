package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MediaPillFitTest {
    private fun fit(available: Dp, text: Dp, count: Int = 3) = fitMediaPills(available, count) { text * it }

    private fun MediaPillFit.width(text: Dp, count: Int = 3) =
        (text * textScale + padding * 2 * count + gap * (count - 1)).value

    @Test
    fun `with room the pills look as they did`() {
        fit(400.dp, 150.dp) shouldBe MediaPillFit(14.dp, 6.dp, 1f)
        fit(Dp.Infinity, 150.dp) shouldBe MediaPillFit(14.dp, 6.dp, 1f)
    }

    @Test
    fun `a little too wide only tightens the pills`() {
        val fit = fit(240.dp, 160.dp)
        fit.textScale shouldBe 1f
        fit.padding.value shouldBeGreaterThanOrEqual 9f
        fit.width(160.dp) shouldBeLessThanOrEqual 240f
    }

    @Test
    fun `every width in between fits`() {
        for (text in 120..200) {
            fit(236.dp, text.dp).width(text.dp) shouldBeLessThanOrEqual 236f
        }
    }

    @Test
    fun `much too wide also makes the text smaller, to a limit`() {
        fit(236.dp, 200.dp).textScale shouldBe 0.85f
        fit(236.dp, 400.dp) shouldBe MediaPillFit(9.dp, 4.dp, 0.8f)
    }

    @Test
    fun `one pill has no gap to give`() {
        fit(100.dp, 60.dp, count = 1) shouldBe MediaPillFit(14.dp, 6.dp, 1f)
    }
}
