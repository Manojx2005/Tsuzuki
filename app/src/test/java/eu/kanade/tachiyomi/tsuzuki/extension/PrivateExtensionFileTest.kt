package eu.kanade.tachiyomi.tsuzuki.extension

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class PrivateExtensionFileTest {

    @TempDir
    lateinit var filesDir: File

    @Test
    fun `the first private extension creates the folder it goes to`() {
        val target = File(filesDir, "exts/some.extension.ext")

        val staged = stagingFileFor(target)

        staged.isFile shouldBe true
        staged.parentFile shouldBe target.parentFile
        target.exists() shouldBe false
    }
}
