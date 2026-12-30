package eu.kanade.tachiyomi.tsuzuki.extension

import eu.kanade.tachiyomi.extension.model.Extension
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import mihon.domain.extension.model.ContentWarning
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

    @Test
    fun `an update only comes from a store with the key of the installed extension`() {
        val stores = listOf(listing("mine", 3), listing("other", 9), listing("mine", 5), listing("mine", 4))

        installed("mine").findUpdate(stores)?.versionCode shouldBe 5
        installed("third").findUpdate(stores) shouldBe null
        installed("mine").findUpdate(listOf(listing("mine", 2))) shouldBe null
        installed("mine").findListing(listOf(listing("mine", 2)))?.versionCode shouldBe 2
    }

    @Test
    fun `a rebuilt extension with a newer library is an update too`() {
        installed("mine").findUpdate(listOf(listing("mine", 2, libVersion = 1.6)))?.libVersion shouldBe 1.6
    }

    private fun installed(key: String) = Extension.Installed(
        name = "A", pkgName = "a", versionName = "", versionCode = 2, libVersion = 1.5, lang = "en",
        contentWarning = ContentWarning.SAFE, isNovel = false, pkgFactory = null, sources = emptyList(), icon = null,
        isShared = true, signatures = listOf(key),
    )

    private fun listing(key: String, version: Long, libVersion: Double = 1.5) = mockk<Extension.Available> {
        every { pkgName } returns "a"
        every { versionCode } returns version
        every { this@mockk.libVersion } returns libVersion
        every { store.signingKey } returns key
    }
}
