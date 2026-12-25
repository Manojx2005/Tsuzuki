package eu.kanade.tachiyomi.tsuzuki.download

import com.hippo.unifile.UniFile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream

class FolderCopyTest {

    @Test
    fun `a folder that can not be read is not copied`() {
        val unreadable = mockk<UniFile> { every { listFiles() } returns null }
        copyFolderContents(unreadable, mockk()) shouldBe false

        val chapter = mockk<UniFile> {
            every { name } returns "Chapter 1"
            every { isDirectory } returns true
            every { listFiles() } returns null
        }
        val book = mockk<UniFile> { every { listFiles() } returns arrayOf(chapter) }
        val dest = mockk<UniFile> {
            every { findFile(any()) } returns null
            every { createDirectory("Chapter 1") } returns mockk()
        }
        copyFolderContents(book, dest) shouldBe false
    }

    @Test
    fun `every file is copied`() {
        val copied = ByteArrayOutputStream()
        val page = mockk<UniFile> {
            every { name } returns "001.html"
            every { isDirectory } returns false
            every { openInputStream() } returns "Text".byteInputStream()
        }
        val book = mockk<UniFile> { every { listFiles() } returns arrayOf(page) }
        val target = mockk<UniFile> { every { openOutputStream() } returns copied }
        val dest = mockk<UniFile> { every { createFile("001.html") } returns target }

        copyFolderContents(book, dest) shouldBe true
        copied.toString() shouldBe "Text"
    }

    @Test
    fun `a file that could not be written completely is removed`(@TempDir folder: File) {
        val file = File(folder, "Book.epub")

        shouldThrow<IOException> {
            writeOrDelete(file) {
                it.write(1)
                throw IOException("No space left on device")
            }
        }
        file.exists() shouldBe false

        writeOrDelete(file) { it.write(1) }
        file.length() shouldBe 1L
    }

    @Test
    fun `a picked file that is gone or no longer allowed does not stop the import`() {
        openOrNull { throw FileNotFoundException("Volume 2.epub") } shouldBe null
        openOrNull { throw SecurityException("Permission denied") } shouldBe null
        openOrNull { "Text".byteInputStream() }?.readBytes()?.decodeToString() shouldBe "Text"
    }

    @Test
    fun `an imported file that did not fit is removed`() {
        val full = object : OutputStream() {
            override fun write(b: Int): Unit = throw IOException("No space left on device")
        }
        val target = mockk<UniFile> {
            every { name } returns "Volume 3.epub"
            every { openOutputStream() } returns full
            every { delete() } returns true
        }

        copyOrDelete("Text".byteInputStream(), target) shouldBe false
        verify(exactly = 1) { target.delete() }
    }

    @Test
    fun `a download that can not get its name is not finished`() {
        val temporary = mockk<UniFile> { every { renameTo("Chapter 1.cbz") } returns false }
        val empty = mockk<UniFile> { every { findFile("Chapter 1.cbz") } returns null }
        val holdsIt = mockk<UniFile> { every { findFile("Chapter 1.cbz") } returns mockk() }

        shouldThrow<IOException> { publishDownload(temporary, empty, "Chapter 1.cbz") }
        publishDownload(temporary, holdsIt, "Chapter 1.cbz")
    }
}
