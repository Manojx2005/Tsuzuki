package eu.kanade.tachiyomi.ui.reader.loader

import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import mihon.core.archive.ArchiveReader
import mihon.core.archive.EpubReader
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

/** Every open entry of an archive holds native memory until it is closed. */
class ArchivePageLoaderTest {
    private val open = mutableSetOf<InputStream>()

    @Test
    fun `a picture of a downloaded novel is closed after reading`() = runTest {
        val reader = archiveOf("a.jpg" to "picture")

        val bytes = ArchivePageLoader(reader).getPageDataStream("a.jpg")!!.readBytes()

        assertEquals("picture", bytes.decodeToString())
        assertEquals(0, open.size)
    }

    @Test
    fun `reading a chapter of a book closes the entry that was only looked for`() {
        val reader = archiveOf(
            "META-INF/container.xml" to
                """<container><rootfiles><rootfile full-path="b.opf"/></rootfiles></container>""",
            "b.opf" to "<package><manifest/><spine/></package>",
            "c.xhtml" to "<html><body><p>Text</p></body></html>",
        )

        EpubReader(reader).getChapterContent("c.xhtml")

        assertEquals(0, open.size)
    }

    private fun archiveOf(vararg files: Pair<String, String>): ArchiveReader {
        val contents = files.toMap()
        return mockk {
            every { getInputStream(any()) } answers {
                contents[firstArg<String>()]?.let { Entry(it) } as InputStream?
            }
        }
    }

    private inner class Entry(text: String) : ByteArrayInputStream(text.toByteArray()) {
        init {
            open += this
        }

        override fun close() {
            open -= this
        }
    }
}
