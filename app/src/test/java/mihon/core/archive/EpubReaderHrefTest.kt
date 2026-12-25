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
        val files = book("""<item id="c" href="Chapter+1.xhtml"/>""") + ("OPS/Chapter+1.xhtml" to page("<p>Text</p>"))
        val reader = EpubReader(archiveOf(files))

        val href = reader.getTableOfContents().single().href

        reader.getChapterContent(href) shouldContain "Text"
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
}
