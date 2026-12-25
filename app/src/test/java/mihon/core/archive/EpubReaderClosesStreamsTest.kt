package mihon.core.archive

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

/** Each entry that is opened holds native memory until it is closed. */
class EpubReaderClosesStreamsTest {

    private var open = 0

    @Test
    fun `reading a chapter closes everything it opened`() {
        val files = mapOf(
            "META-INF/container.xml" to
                """<container><rootfiles><rootfile full-path="OPS/b.opf"/></rootfiles></container>""",
            "OPS/b.opf" to """<package><manifest><item id="c" href="c.xhtml"/></manifest>""" +
                """<spine><itemref idref="c"/></spine></package>""",
            "OPS/c.xhtml" to "<html><body><p>Text</p></body></html>",
        )
        val archive = mockk<ArchiveReader>()
        every { archive.getInputStream(any()) } answers {
            files[firstArg<String>()]?.let { counted(it.toByteArray()) }
        }

        EpubReader(archive).getChapterContent("OPS/c.xhtml") shouldContain "Text"

        open shouldBe 0
    }

    private fun counted(bytes: ByteArray): InputStream {
        open++
        return object : ByteArrayInputStream(bytes) {
            private var closed = false

            override fun close() {
                if (!closed) open--
                closed = true
            }
        }
    }
}
