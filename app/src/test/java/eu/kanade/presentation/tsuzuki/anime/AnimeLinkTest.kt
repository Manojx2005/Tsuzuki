package eu.kanade.presentation.tsuzuki.anime

import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime

class AnimeLinkTest {
    private val show = Anime.create().copy(url = "/anime/one", title = "One")

    @Test
    fun `an online source gives its page`() {
        val source = mockk<AnimeHttpSource> { every { getAnimeUrl(any()) } returns "https://example.org/anime/one" }
        animeLink(show, source) shouldBe "https://example.org/anime/one"
    }

    @Test
    fun `a show without a web page is left out`() {
        animeLink(show, null) shouldBe null
    }

    @Test
    fun `a source that fails is left out`() {
        val source = mockk<AnimeHttpSource> { every { getAnimeUrl(any()) } throws IllegalStateException("no page") }
        animeLink(show, source) shouldBe null
    }
}
