package eu.kanade.tachiyomi.tsuzuki.reader

import androidx.compose.ui.graphics.Color
import eu.kanade.presentation.theme.tsuzuki.ColourTokens
import eu.kanade.presentation.theme.tsuzuki.DotTokens
import eu.kanade.presentation.theme.tsuzuki.textContrast
import eu.kanade.tachiyomi.ui.reader.viewer.text.textview.NovelTextRenderer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FailedPictureTest {
    private val navy = 0xff1c2b4a.toInt()
    private val white = 0xffffffff.toInt()
    private val paper = 0xfff7f3ea.toInt()
    private val dark = 0xff242424.toInt()

    @Test
    fun `dot keeps the board's tile on every page theme`() {
        val expected = FailedPictureColors(
            fill = 0xff0d0d0d.toInt(),
            line = 0xff262626.toInt(),
            ink = white,
            muted = 0xff8a8a8a.toInt(),
            accent = 0xffff2d2d.toInt(),
        )
        assertEquals(expected, failedPictureColors(DotTokens, 0xff000000.toInt(), white))
        assertEquals(expected, failedPictureColors(DotTokens, paper, dark))
    }

    @Test
    fun `colour uses the accent only where it can be read`() {
        assertEquals(0xffe9b44c.toInt(), failedPictureColors(ColourTokens, navy, white).accent)
        assertEquals(dark, failedPictureColors(ColourTokens, paper, dark).accent)
    }

    @Test
    fun `every colour label is readable on its box`() {
        listOf(navy to white, paper to dark).forEach { (page, ink) ->
            val colors = failedPictureColors(ColourTokens, page, ink)
            assertTrue(textContrast(Color(colors.ink), Color(colors.fill)) >= 4.5f)
            assertTrue(textContrast(Color(colors.accent), Color(colors.fill)) >= 3f)
        }
    }

    @Test
    fun `the style carries the look for the web reader`() {
        val dot = failedPictureCss(FailedPictureLook(true, failedPictureColors(DotTokens, navy, white)))
        assertTrue(dot.contains("--tsz-picture-fill: #0d0d0dff"))
        assertTrue(dot.contains("--tsz-picture-case: uppercase"))
        val colour = failedPictureCss(FailedPictureLook(false, failedPictureColors(ColourTokens, navy, white)))
        assertTrue(colour.contains("--tsz-picture-case: none"))
    }

    @Test
    fun `copied text leaves pictures out`() {
        assertEquals("before\nafter", "before\n${PICTURE_CHAR}after".withoutPictures())
        assertEquals("plain", "plain".withoutPictures())
    }

    @Test
    fun `only paragraphs that begin with a picture lose their indent`() {
        val text = " ${PICTURE_CHAR}\nText $PICTURE_CHAR\n\n"
        assertTrue(NovelTextRenderer.startsWithPicture(text, 0, 3))
        assertFalse(NovelTextRenderer.startsWithPicture(text, 3, 10))
        assertFalse(NovelTextRenderer.startsWithPicture(text, 10, 11))
    }
}
