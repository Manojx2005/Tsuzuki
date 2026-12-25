package eu.kanade.domain.manga.interactor

import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.metadata.tachiyomi.MangaDetails

class ImportEpubDetailsTest {

    @Test
    fun `the title is written even when nothing else is known`() {
        importedDetailsJson("My title", null, " ", emptyList()) shouldBe """{"title":"My title"}"""
    }

    @Test
    fun `any text comes back as it was`() {
        val description = "A \"quote\", a back\\slash,\r\na tab\t and \u0001"
        val read = Json.decodeFromString<MangaDetails>(
            importedDetailsJson("C:\\books \"x\"", "A\\B", description, listOf("Sci-fi", "\"New\"")),
        )

        read.title shouldBe "C:\\books \"x\""
        read.author shouldBe "A\\B"
        read.description shouldBe description
        read.genre shouldBe listOf("Sci-fi", "\"New\"")
    }
}
