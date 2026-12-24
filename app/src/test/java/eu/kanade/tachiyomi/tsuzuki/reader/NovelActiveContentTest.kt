package eu.kanade.tachiyomi.tsuzuki.reader

import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.HtmlUtils
import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.RenderTarget
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The reader's page has a bridge into the app that every frame can call, so a chapter must not bring its own code. */
class NovelActiveContentTest {

    private fun removeActiveContent(html: String) = HtmlUtils.sanitizeForRender(
        html,
        RenderTarget.WEB_VIEW,
        keepEmbeddedCss = true,
        keepEmbeddedJs = false,
        blockMedia = false,
    )

    @Test
    fun `ordinary chapter text is returned as it came`() {
        val html = "<p>One  morning,\n<em>on time</em>.</p><img src=\"https://x.com/a.jpg\" alt=\"a\">"
        assertEquals(html, removeActiveContent(html))
    }

    @Test
    fun `event handlers go and the element stays`() {
        val html = "<p>Text</p><img src=\"https://x.com/a.jpg\" onerror=\"Android.loadNextChapter()\">" +
            "<b/onclick=x()>B</b>"
        val clean = removeActiveContent(html)
        assertFalse(clean.contains("Android") || clean.contains("onclick"))
        assertTrue(clean.contains("<p>Text</p><img src=\"https://x.com/a.jpg\">"))
    }

    @Test
    fun `script links go in any spelling and normal links stay`() {
        val clean = removeActiveContent(
            "<a href=\" jAva\tscript:x()\">bad</a><a href=\"https://x.com/javascript:guide\">good</a>",
        )
        assertEquals("<a>bad</a><a href=\"https://x.com/javascript:guide\">good</a>", clean)
    }

    @Test
    fun `frames and unclosed scripts go`() {
        assertEquals("<p>a</p><p>b</p>", removeActiveContent("<p>a</p><iframe src=\"https://x.com\"></iframe><p>b</p>"))
        assertEquals("<p>a</p>", removeActiveContent("<p>a</p><script>Android.loadNextChapter()"))
    }
}
