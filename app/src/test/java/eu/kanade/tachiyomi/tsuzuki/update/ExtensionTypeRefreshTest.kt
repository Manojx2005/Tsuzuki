package eu.kanade.tachiyomi.tsuzuki.update

import eu.kanade.tachiyomi.extension.model.Extension
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import mihon.domain.extension.model.ContentWarning
import mihon.domain.extension.model.ExtensionStore
import org.junit.jupiter.api.Test

class ExtensionTypeRefreshTest {
    private fun extension(name: String, store: String, isNovel: Boolean, version: Long = 1) = Extension.Available(
        name = name,
        pkgName = name,
        versionName = "$version",
        versionCode = version,
        libVersion = 1.5,
        lang = "en",
        contentWarning = ContentWarning.SAFE,
        isNovel = isNovel,
        sources = emptyList(),
        apkUrl = "",
        iconUrl = "",
        store = ExtensionStore(store, store, store, "", ExtensionStore.Contact("", null), false, null),
    )

    private val known = listOf(
        extension("manga", "manga-store", isNovel = false),
        extension("novel", "novel-store", isNovel = true),
        extension("mixed-manga", "mixed-store", isNovel = false),
        extension("mixed-novel", "mixed-store", isNovel = true),
    )

    @Test
    fun `only stores that have nothing of the type are left alone`() {
        storesOfOtherType(known, isNovel = false) shouldBe setOf("novel-store")
        storesOfOtherType(known, isNovel = true) shouldBe setOf("manga-store")
        storesOfOtherType(emptyList(), isNovel = true) shouldBe emptySet()
    }

    @Test
    fun `a manga refresh keeps the novels, takes the new versions and drops what is gone`() {
        val fetched = listOf(extension("manga", "manga-store", isNovel = false, version = 2))
        val after = extensionsAfterRefresh(known, fetched, setOf("novel-store"), emptySet(), emptySet())
        after.map { it.pkgName to it.versionCode } shouldContainExactlyInAnyOrder listOf("novel" to 1L, "manga" to 2L)
    }

    @Test
    fun `without an answer nothing known is lost`() {
        extensionsAfterRefresh(
            known,
            emptyList(),
            skipped = setOf("novel-store"),
            disabled = emptySet(),
            failed = setOf("manga-store", "mixed-store"),
        ) shouldBe known
    }

    @Test
    fun `a store that was turned off does not come back`() {
        val fetched = listOf(extension("manga", "manga-store", isNovel = false))
        extensionsAfterRefresh(known, fetched, setOf("novel-store"), setOf("novel-store"), emptySet()) shouldBe fetched
    }

    @Test
    fun `a successful store does not replace cached results from a failed store`() {
        val fetched = listOf(extension("manga", "manga-store", isNovel = false, version = 2))
        val after = extensionsAfterRefresh(
            known,
            fetched,
            skipped = emptySet(),
            disabled = emptySet(),
            failed = setOf("mixed-store"),
        )

        after.map { it.pkgName to it.versionCode } shouldContainExactlyInAnyOrder
            listOf("manga" to 2L, "mixed-manga" to 1L, "mixed-novel" to 1L)
    }

    @Test
    fun `a refresh of everything is taken as it is`() {
        extensionsAfterRefresh(known, emptyList(), emptySet(), emptySet(), emptySet()) shouldBe emptyList()
    }
}
