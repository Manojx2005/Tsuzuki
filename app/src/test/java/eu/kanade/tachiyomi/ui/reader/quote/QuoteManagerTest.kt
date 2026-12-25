package eu.kanade.tachiyomi.ui.reader.quote

import android.text.TextUtils
import com.hippo.unifile.UniFile
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException

class QuoteManagerTest {

    @TempDir
    lateinit var folder: File

    @BeforeEach
    fun setUp() {
        mockkStatic(TextUtils::class)
        every { TextUtils.isEmpty(any()) } answers { firstArg<CharSequence?>().isNullOrEmpty() }
    }

    @AfterEach
    fun tearDown() = unmockkStatic(TextUtils::class)

    private val file get() = File(folder, "Source/Book.json")

    private fun manager() = QuoteManager(mockk()) { UniFile.fromFile(folder) }

    private fun quote(text: String) = Quote(id = text, chapterName = "Chapter 1", content = text)

    @Test
    fun `quotes are added after the saved ones`() {
        manager().addQuote("Source", "Book", quote("One")) shouldBe true
        manager().addQuote("Source", "Book", quote("Two")) shouldBe true

        manager().getQuotes("Source", "Book").map { it.content } shouldBe listOf("One", "Two")
    }

    @Test
    fun `a damaged file is put aside before a new quote is saved`() {
        file.parentFile!!.mkdirs()
        file.writeText("{ \"quotes\": [ { \"id\": \"1\", \"content\": \"Half")

        manager().addQuote("Source", "Book", quote("New")) shouldBe true

        manager().getQuotes("Source", "Book").map { it.content } shouldBe listOf("New")
        val aside = file.parentFile!!.listFiles()!!.single { ".damaged-" in it.name }
        aside.readText().endsWith("Half") shouldBe true
    }

    @Test
    fun `a file that can not be read now is left alone`() {
        val saved = mockk<UniFile> {
            every { exists() } returns true
            every { openInputStream() } throws IOException("Storage is gone")
        }
        val source = mockk<UniFile> { every { findFile("Book.json") } returns saved }
        val root = mockk<UniFile> { every { findFile("Source") } returns source }
        val manager = QuoteManager(mockk()) { root }

        manager.addQuote("Source", "Book", quote("New")) shouldBe false
        manager.removeQuote("Source", "Book", "One") shouldBe false

        verify(exactly = 0) { saved.delete() }
    }
}
