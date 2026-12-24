package eu.kanade.presentation.tsuzuki.anime

import eu.kanade.tachiyomi.ui.library.LibrarySearchSpec
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime

class AnimeLibrarySearchTest {
    private val show = Anime(
        source = 1,
        url = "/frieren",
        title = "Frieren",
        id = 12,
        author = "Kanehito Yamada",
        artist = "Tsukasa Abe",
        description = "An elf mage after the journey",
        genre = listOf("Fantasy", "Slice of Life"),
        alternativeTitles = listOf("Sousou no Frieren"),
    )

    private fun matches(
        query: String,
        regex: Boolean = false,
        url: Boolean = false,
        alternativeTitles: Boolean = true,
    ) = matchesAnimeSearch(show, LibrarySearchSpec.parse(query, regex, url), "Example Source", alternativeTitles)

    @Test
    fun `a term matches the title, people, description, genre and source`() {
        listOf("frieren", "yamada", "abe", "elf mage", "slice of", "example").forEach { assertTrue(matches(it), it) }
        assertFalse(matches("naruto"))
    }

    @Test
    fun `comma terms must all match and a minus leaves one out`() {
        assertTrue(matches("fantasy, yamada"))
        assertFalse(matches("fantasy, horror"))
        assertTrue(matches("fantasy, -horror"))
        assertFalse(matches("frieren, -fantasy"))
    }

    @Test
    fun `a term still being typed does not empty the library`() {
        assertTrue(matches("-"))
        assertTrue(matches("fantasy, -"))
        assertTrue(matches("fantasy,"))
    }

    @Test
    fun `prefixes search one field`() {
        assertTrue(matches("author: yamada"))
        assertFalse(matches("artist: yamada"))
        assertTrue(matches("tag: fantasy"))
        assertTrue(matches("source: example"))
        assertTrue(matches("id: 12"))
        assertFalse(matches("id: 1"))
        assertFalse(matches("chapter: 1"))
    }

    @Test
    fun `other titles, addresses and patterns follow the search settings`() {
        assertTrue(matches("sousou"))
        assertFalse(matches("sousou", alternativeTitles = false))
        assertFalse(matches("/frieren"))
        assertTrue(matches("/frieren", url = true))
        assertTrue(matches("^fri.*n$", regex = true))
        assertFalse(matches("^fri.*n$"))
    }
}
