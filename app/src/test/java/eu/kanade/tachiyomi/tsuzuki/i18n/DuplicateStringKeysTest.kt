package eu.kanade.tachiyomi.tsuzuki.i18n

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** The app's own texts silently replace a shared text with the same key, so no key may be in both. */
class DuplicateStringKeysTest {
    @Test
    fun `no text key is both in the app and in the shared translations`() {
        val app = keys(File("src/main/res"))
        val shared = listOf("../i18n", "../i18n-novel").flatMapTo(mutableSetOf()) {
            keys(File(it, "src/commonMain/moko-resources"))
        }
        assertTrue(app.isNotEmpty() && shared.isNotEmpty())
        assertEquals(emptySet<String>(), app intersect shared)
    }

    private fun keys(folder: File): Set<String> = folder.walkTopDown()
        .filter { it.extension == "xml" }
        .flatMap { KEY.findAll(it.readText()).map { match -> match.groupValues[1] } }
        .toSet()

    private companion object {
        val KEY = Regex("<string name=\"([^\"]+)\"")
    }
}
