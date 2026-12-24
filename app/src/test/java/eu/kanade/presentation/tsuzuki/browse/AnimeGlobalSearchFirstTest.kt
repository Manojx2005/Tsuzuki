package eu.kanade.presentation.tsuzuki.browse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class AnimeGlobalSearchFirstTest {

    @Test
    fun `opens a submitted query using only pinned anime sources`() {
        AnimeGlobalSearch.openAnimeFirst("Lantern", pinnedOnly = true)
        assertEquals(AnimeGlobalSearch.InitialSearch("Lantern", true), AnimeGlobalSearch.consumeAnimeFirst())
        assertNull(AnimeGlobalSearch.consumeAnimeFirst())
    }

    @Test
    fun `a request from anime details carries its query once`() {
        AnimeGlobalSearch.openAnimeFirst("One Piece")
        assertEquals(AnimeGlobalSearch.InitialSearch("One Piece", false), AnimeGlobalSearch.consumeAnimeFirst())
        assertNull(AnimeGlobalSearch.consumeAnimeFirst())
    }

    @Test
    fun `the Browse toolbar request opens the Anime pill with no query`() {
        AnimeGlobalSearch.openAnimeFirst()
        assertEquals(AnimeGlobalSearch.InitialSearch("", false), AnimeGlobalSearch.consumeAnimeFirst())
    }

    @Test
    fun `nothing is requested by default`() {
        AnimeGlobalSearch.consumeAnimeFirst()
        assertNull(AnimeGlobalSearch.consumeAnimeFirst())
    }
}
