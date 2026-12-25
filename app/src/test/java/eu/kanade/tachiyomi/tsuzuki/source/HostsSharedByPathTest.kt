package eu.kanade.tachiyomi.tsuzuki.source

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class HostsSharedByPathTest {

    private val hosts = hostsWithPath(
        listOf("https://www.Site.com/en", "https://site.com/fr/", "https://whole.org/", "other.net", "", "not a url"),
    )

    @Test
    fun `only sources for a part of a site make its host ambiguous`() {
        hosts shouldBe setOf("site.com")
    }

    @Test
    fun `links on that site and its mirrors are matched one by one`() {
        isSharedByPath("site.com", hosts) shouldBe true
        isSharedByPath("m.site.com", hosts) shouldBe true
        isSharedByPath("whole.org", hosts) shouldBe false
        isSharedByPath("notsite.com", hosts) shouldBe false
    }
}
