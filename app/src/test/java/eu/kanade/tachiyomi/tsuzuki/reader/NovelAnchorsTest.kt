package eu.kanade.tachiyomi.tsuzuki.reader

import io.kotest.matchers.shouldBe
import org.jsoup.Jsoup
import org.junit.jupiter.api.Test

class NovelAnchorsTest {

    private fun written(html: String): String {
        val doc = Jsoup.parse(html)
        doc.outputSettings().prettyPrint(false)
        NovelAnchors().writeInto(doc)
        return doc.body().html()
    }

    @Test
    fun `a mark is found again with its index`() {
        val text = "ab" + anchorMark(0) + "cd" + anchorMark(12) + anchorMark(3) + "e"
        val marks = anchorMarks(text)
        marks.map { it.second } shouldBe listOf(0, 12, 3)
        marks.asReversed().fold(text) { rest, (range, _) -> rest.removeRange(range) } shouldBe "abcde"
    }

    @Test
    fun `a name is written before the text it belongs to`() {
        written("<p id=\"a\"> One</p><h2><a name=\"b\">Two</a></h2>") shouldBe
            "<p id=\"a\"> ${anchorMark(0)}One</p><h2><a name=\"b\">${anchorMark(1)}Two</a></h2>"
    }

    @Test
    fun `an empty place takes the next text or picture and adds no line of its own`() {
        written("<p><a id=\"a\"></a></p><p>One</p><div id=\"b\"><img src=\"x.png\"></div>") shouldBe
            "<p><a id=\"a\"></a></p><p>${anchorMark(0)}One</p>" +
            "<div id=\"b\">${anchorMark(1)}<img src=\"x.png\"></div>"
    }

    @Test
    fun `a place after the last text is left out`() {
        written("<p>One</p><a id=\"end\"></a>") shouldBe "<p>One</p><a id=\"end\"></a>"
    }
}
