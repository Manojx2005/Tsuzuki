package eu.kanade.tachiyomi.tsuzuki.extension

import io.kotest.matchers.shouldBe
import io.mockk.mockk
import mihon.domain.extension.repository.ExtensionCatalogues
import org.junit.jupiter.api.Test

class ExtensionUpdateCheckTest {

    @Test
    fun `a check while offline is made again the next time`() {
        ExtensionCatalogues(emptyList(), setOf("store")).countsAsCheck() shouldBe false
    }

    @Test
    fun `one dead store does not make every start check again`() {
        ExtensionCatalogues(listOf(mockk()), setOf("store")).countsAsCheck() shouldBe true
    }

    @Test
    fun `a check without stores counts`() {
        ExtensionCatalogues(emptyList(), emptySet()).countsAsCheck() shouldBe true
    }
}
