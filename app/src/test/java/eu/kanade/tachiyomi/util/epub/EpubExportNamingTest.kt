package eu.kanade.tachiyomi.util.epub

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class EpubExportNamingTest {

    @TempDir
    lateinit var folder: File

    @Test
    fun `books with the same title get their own files`() {
        val names = List(3) {
            EpubExportNaming.unusedFile(folder, "Vol. 1 [2ch].epub").apply { writeText("$it") }.name
        }

        names shouldBe listOf("Vol. 1 [2ch].epub", "Vol. 1 [2ch] (2).epub", "Vol. 1 [2ch] (3).epub")
        File(folder, names.first()).readText() shouldBe "0"
    }
}
