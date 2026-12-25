package eu.kanade.tachiyomi.tsuzuki.update

import eu.kanade.tachiyomi.jsplugin.model.JsPlugin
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
}
