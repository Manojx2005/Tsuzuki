package mihon.core.archive

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import java.io.InputStream

/** A book without a named cover: finding a picture must not open every chapter. */
class EpubReaderCoverSearchTest {

    @Test
    fun `a long book without pictures opens no chapter`() {
        val archive = archiveOf(book(pages = 500) { "<p>Text</p>" })

        EpubReader(archive).getFirstImageFromPages() shouldBe null

        verify(exactly = 0) { archive.getInputStream(match { it.startsWith("OPS/c") }) }
    }

    @Test
    fun `the search stops at the first picture`() {
        val archive = archiveOf(
            book(pages = 500) {
                if (it >=
                    2
                ) {
                    "<img src=\"img/$it.jpg\"/>"
                } else {
                    "<p>Text</p>"
                }
            } + ("OPS/img/2.jpg" to ""),
        )

        EpubReader(archive).getFirstImageFromPages() shouldBe "OPS/img/2.jpg"

        verify(exactly = 3) { archive.getInputStream(match { it.startsWith("OPS/c") }) }
    }

    @Test
    fun `only the opening pages are searched`() {
        val archive = archiveOf(
            book(pages = 500) { if (it == 400) "<img src=\"x.PNG\"/>" else "<p>Text</p>" } + ("OPS/x.PNG" to ""),
        )

        EpubReader(archive).getFirstImageFromPages() shouldBe null

        verify(exactly = 30) { archive.getInputStream(match { it.startsWith("OPS/c") }) }
    }

    @Test
    fun `a page missing from the file is skipped`() {
        val files = book(pages = 3) { "<img src=\"$it.jpg\"/>" } + ("OPS/1.jpg" to "") - "OPS/c0.xhtml"

        EpubReader(archiveOf(files)).getFirstImageFromPages() shouldBe "OPS/1.jpg"
    }

    private fun book(pages: Int, body: (Int) -> String): Map<String, String> = buildMap {
        put(
            "META-INF/container.xml",
            """<container><rootfiles><rootfile full-path="OPS/b.opf"/></rootfiles></container>""",
        )
        val items = (0 until pages).joinToString("") {
            """<item id="c$it" href="c$it.xhtml" media-type="application/xhtml+xml"/>"""
        }
        val spine = (0 until pages).joinToString("") { """<itemref idref="c$it"/>""" }
        put("OPS/b.opf", "<package><manifest>$items</manifest><spine>$spine</spine></package>")
        repeat(pages) { put("OPS/c$it.xhtml", "<html><body>${body(it)}</body></html>") }
    }

    private fun archiveOf(files: Map<String, String>): ArchiveReader = mockk {
        every { getInputStream(any()) } answers { files[firstArg<String>()]?.byteInputStream() as InputStream? }
        every { useEntries(any<(Sequence<ArchiveEntry>) -> Any?>()) } answers {
            firstArg<(Sequence<ArchiveEntry>) -> Any?>().invoke(files.keys.asSequence().map { ArchiveEntry(it, true) })
        }
    }
}
