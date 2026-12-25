package eu.kanade.tachiyomi.tsuzuki.storage

import android.text.TextUtils
import com.hippo.unifile.UniFile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException

class SafeReplaceTest {

    @TempDir
    lateinit var dir: File

    private val folder by lazy { UniFile.fromFile(dir)!! }

    @BeforeEach
    fun setUp() {
        mockkStatic(TextUtils::class)
        every { TextUtils.isEmpty(any()) } answers { firstArg<CharSequence?>().isNullOrEmpty() }
    }

    @AfterEach
    fun tearDown() = unmockkStatic(TextUtils::class)

    @Test
    fun `a shorter text replaces a longer one and nothing else is left`() {
        folder.replaceText("a.js", "a long old text")
        folder.replaceText("a.js", "new")

        contents() shouldBe mapOf("a.js" to "new")
    }

    @Test
    fun `the old file stays when the new one can't be written`() {
        File(dir, "a.js").writeText("old")
        val broken = mockk<UniFile>(relaxed = true) { every { openOutputStream() } throws IOException("disk full") }
        val full = mockk<UniFile> {
            every { findFile(any()) } answers { folder.findFile(firstArg()) }
            every { createFile(any()) } returns broken
        }

        shouldThrow<IOException> { full.replaceText("a.js", "new") }

        contents() shouldBe mapOf("a.js" to "old")
    }

    @Test
    fun `the old file comes back when the new one can't take its place`() {
        File(dir, "a.js").writeText("old")
        val stuck = mockk<UniFile>(relaxed = true) {
            every { openOutputStream() } answers { File(dir, "unused").outputStream() }
            every { renameTo(any()) } returns false
        }
        val stubborn = mockk<UniFile> {
            every { findFile(any()) } answers { folder.findFile(firstArg()) }
            every { createFile(any()) } returns stuck
        }

        shouldThrow<IOException> { stubborn.replaceText("a.js", "new") }

        File(dir, "a.js").readText() shouldBe "old"
        File(dir, "a.js.old").exists() shouldBe false
    }

    @Test
    fun `after a sudden stop the old file is put back`() {
        File(dir, "a.js.old").writeText("old a")
        File(dir, "b.js.old").writeText("old b")
        File(dir, "b.js").writeText("new b")

        folder.restoreReplaced()

        contents() shouldBe mapOf("a.js" to "old a", "b.js" to "new b")
    }

    @Test
    fun `a name can't leave the folder`() {
        shouldThrow<IllegalArgumentException> { folder.replaceText("../a.js", "new") }
    }

    @Test
    fun `a plain file is replaced as a whole`() {
        val file = File(dir, "queue.json")
        file.replaceText("a long old text")
        file.replaceText("new")

        contents() shouldBe mapOf("queue.json" to "new")
    }

    private fun contents() = dir.listFiles()!!.associate { it.name to it.readText() }
}
