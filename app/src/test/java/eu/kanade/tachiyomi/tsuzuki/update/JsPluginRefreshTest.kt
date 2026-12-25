package eu.kanade.tachiyomi.tsuzuki.update

import eu.kanade.tachiyomi.jsplugin.model.JsPlugin
import eu.kanade.tachiyomi.jsplugin.model.JsPluginRepository
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class JsPluginRefreshTest {

    private fun plugin(id: String, repository: String?) = JsPlugin(
        id = id,
        name = id,
        site = "",
        lang = "English",
        version = "1.0.0",
        url = "",
        iconUrl = "",
        repositoryUrl = repository,
    )

    private val known = listOf(plugin("one", "a"), plugin("two", "b"), plugin("three", null))

    @Test
    fun `the plugins of a repository that did not answer stay`() {
        pluginsOfFailedRepositories(known, setOf("a")).map { it.id } shouldBe listOf("one")
    }

    @Test
    fun `offline nothing known from a repository is lost`() {
        pluginsOfFailedRepositories(known, setOf("a", "b")).map { it.id } shouldBe listOf("one", "two")
    }

    @Test
    fun `after a full answer nothing old is kept`() {
        pluginsOfFailedRepositories(known, emptySet()) shouldBe emptyList()
    }

    @Test
    fun `a repository that was just added is asked for its plugins`() {
        val repositories = listOf(JsPluginRepository("a", "a"), JsPluginRepository("b", "b"))

        isPluginListComplete(listOf(plugin("one", "a")), repositories) shouldBe false
        isPluginListComplete(listOf(plugin("one", "a"), plugin("two", "b")), repositories) shouldBe true
    }

    @Test
    fun `a repository that was switched off loses its plugins`() {
        val repositories = listOf(JsPluginRepository("a", "a"), JsPluginRepository("b", "b", enabled = false))

        isPluginListComplete(listOf(plugin("one", "a"), plugin("two", "b")), repositories) shouldBe false
        isPluginListComplete(listOf(plugin("one", "a")), repositories) shouldBe true
    }

    @Test
    fun `a plugin version is compared by its numbers`() {
        (comparePluginVersions("1.9.0", "1.10.0") < 0) shouldBe true
        (comparePluginVersions("2.0", "1.10.3") > 0) shouldBe true
        comparePluginVersions("1.0", "1.0.0") shouldBe 0
    }
}
