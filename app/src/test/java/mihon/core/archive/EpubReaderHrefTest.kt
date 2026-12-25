package mihon.core.archive

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.io.InputStream

/** Links inside a book are percent-encoded, the names in the archive are not. */
class EpubReaderHrefTest {

    @Test
    fun `a chapter file with a plus in its name is found`() {
        val files =
            book("""<item id="c" href="Chapter+1.xhtml" $PAGE/>""") + ("OPS/Chapter+1.xhtml" to page("<p>Text</p>"))
        val reader = EpubReader(archiveOf(files))

        val href = reader.getTableOfContents().single().href

        reader.getChapterContent(href) shouldContain "Text"
    }

    @Test
    fun `an encoded cover link gives the name in the archive`() {
        val manifest = """<item id="c" href="c.xhtml"/>""" +
            """<item id="i" href="My%20cover.jpg" properties="cover-image"/>"""

        EpubReader(archiveOf(book(manifest))).getCoverImage() shouldBe "OPS/My cover.jpg"
    }

    @Test
    fun `an encoded picture link on a page gives the name in the archive`() {
        val files = book("""<item id="c" href="c.xhtml" $PAGE/>""") +
            ("OPS/c.xhtml" to page("""<img src="img/%E6%8C%BF%E7%B5%B5.jpg"/>"""))

        EpubReader(archiveOf(files)).getImagesFromPages() shouldBe listOf("OPS/img/挿絵.jpg")
    }

    @Test
    fun `an encoded link to the table of contents is followed`() {
        val manifest = """<item id="c" href="c.xhtml"/><item id="n" href="my%20nav.xhtml" properties="nav"/>"""
        val nav = """<nav id="toc"><ol><li><a href="c.xhtml">The beginning</a></li></ol></nav>"""
        val files = book(manifest) + ("OPS/c.xhtml" to page("")) + ("OPS/my nav.xhtml" to page(nav))

        EpubReader(archiveOf(files)).getTableOfContents().single().title shouldBe "The beginning"
    }

    private fun book(manifest: String, metadata: String = ""): Map<String, String> = mapOf(
        "META-INF/container.xml" to
            """<container><rootfiles><rootfile full-path="OPS/b.opf"/></rootfiles></container>""",
        "OPS/b.opf" to "<package><metadata>$metadata</metadata><manifest>$manifest</manifest>" +
            """<spine><itemref idref="c"/></spine></package>""",
    )

    private fun page(body: String) = "<html><body>$body</body></html>"

    private fun archiveOf(files: Map<String, String>): ArchiveReader = mockk {
        every { getInputStream(any()) } answers {
            files[firstArg<String>()]?.byteInputStream() as InputStream?
        }
        every { useEntries(any<(Sequence<ArchiveEntry>) -> Any?>()) } answers {
            firstArg<(Sequence<ArchiveEntry>) -> Any?>().invoke(files.keys.asSequence().map { ArchiveEntry(it, true) })
        }
    }

    private companion object {
        const val PAGE = "media-type=\"application/xhtml+xml\""
    }
}
