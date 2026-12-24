package eu.kanade.tachiyomi.tsuzuki.anime.ui

import eu.kanade.tachiyomi.animesource.model.SAnime
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AnimeRelatedGroupsTest {
    private fun show(address: String) = SAnime.create().apply {
        url = address
        title = address
    }

    @Test
    fun `the show itself, repeats and empty headings are left out`() {
        val groups = listOf(
            AnimeRelatedGroup("Sequel", listOf(show("/a"), show("/b"), show("/b"))),
            AnimeRelatedGroup("Prequel", listOf(show("/a"))),
            AnimeRelatedGroup("Similar", listOf(show("/b"))),
        )

        relatedGroups(groups, ownUrl = "/a").map { group -> group.name to group.shows.map { it.url } } shouldBe
            listOf("Sequel" to listOf("/b"), "Similar" to listOf("/b"))
    }
}
