package eu.kanade.tachiyomi.tsuzuki.anime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.category.anime.model.AnimeCategory
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode

class AnimeWatchExtrasTest {
    private fun ep(id: Long, number: Double, seen: Boolean = false) =
        Episode(animeId = 1, url = "/$id", name = "Ep $number", id = id, seen = seen, episodeNumber = number)

    private val ordered = (1L..8L).map { ep(it, it.toDouble(), seen = it == 4L) }

    @Test
    fun downloadsAheadOnlyWhenCurrentAndNextAreSaved() {
        val result =
            animeEpisodesToDownloadAhead(
                ordered,
                currentId = 2,
                saved = setOf(2, 3),
                inQueue = setOf(2, 3, 6),
                amount = 3,
            )
        // After the next episode (3): 4 is seen, 6 is already queued → 5, 7, 8.
        assertEquals(listOf(5L, 7L, 8L), result.map { it.id })
        assertEquals(emptyList<Long>(), animeEpisodesToDownloadAhead(ordered, 2, setOf(2), emptySet(), 3).map { it.id })
        assertEquals(
            emptyList<Long>(),
            animeEpisodesToDownloadAhead(ordered, 2, setOf(2, 3), emptySet(), 0).map {
                it.id
            },
        )
        assertEquals(emptyList<Long>(), animeEpisodesToDownloadAhead(ordered, 8, setOf(8), emptySet(), 3).map { it.id })
    }

    @Test
    fun newEpisodesSkipKnownSeenRepeatedAndHiddenGroupOnes() {
        val after = listOf(
            ep(1, 1.0, seen = true),
            ep(2, 2.0),
            ep(5, 4.0),
            ep(4, 3.0),
            // A second release of the episode already watched, and one from a hidden group.
            ep(6, 1.0),
            ep(7, 5.0).copy(scanlator = "Hidden"),
        )
        val found = newAnimeEpisodesToDownload(after, knownIds = setOf(1, 2), excludedGroups = setOf("hidden"))
        assertEquals(listOf(4L, 5L), found.map { it.id })
    }

    @Test
    fun duplicatesShareTheRecognisedNumber() {
        val episodes = listOf(ep(1, 5.0), ep(2, 5.0), ep(3, 5.0, seen = true), ep(4, 6.0), ep(5, -1.0), ep(6, -1.0))
        assertEquals(setOf(2L), animeDuplicateEpisodes(episodes, episodes[0]))
        assertEquals(emptySet<Long>(), animeDuplicateEpisodes(episodes, episodes[4]))
    }

    @Test
    fun shelfRulesFollowTheBookCategories() {
        val existing = setOf(0L, 1L, 2L)
        fun allowed(shelves: Set<Long>, included: Set<String> = emptySet(), excluded: Set<String> = emptySet()) =
            animeShelfAllowed(shelves, included, excluded, existing)
        assertTrue(allowed(setOf(1)))
        assertTrue(allowed(setOf(1, 2), included = setOf("1")))
        assertFalse(allowed(setOf(2), included = setOf("1")))
        // Exclude wins.
        assertFalse(allowed(setOf(1, 2), included = setOf("1"), excluded = setOf("2")))
        // No shelf means the default one.
        assertTrue(allowed(emptySet(), included = setOf("0")))
        assertFalse(allowed(emptySet(), excluded = setOf("0")))
        assertFalse(allowed(emptySet(), included = setOf("1")))
        // Shelves that are gone, or unreadable ids, never narrow the rule.
        assertTrue(allowed(setOf(2), included = setOf("9", "x")))
        assertTrue(allowed(setOf(2), excluded = setOf("9")))
    }

    @Test
    fun defaultShelfIsAskedForOnlyWhenThereIsAChoice() {
        val default = AnimeCategory(id = 0, name = "", order = 0, flags = 0)
        val shelves = listOf(default, AnimeCategory(id = 4, name = "Winter", order = 1, flags = 0))
        val ask = AnimeShelfRulePreferences.ASK_FOR_SHELF
        assertNull(defaultAnimeShelves(ask, shelves))
        assertEquals(setOf(0L), defaultAnimeShelves(ask, listOf(default)))
        assertEquals(setOf(0L), defaultAnimeShelves(0, shelves))
        assertEquals(setOf(4L), defaultAnimeShelves(4, shelves))
        // The chosen shelf is gone.
        assertNull(defaultAnimeShelves(7, shelves))
    }

    @Test
    fun watchedEpisodesAreKeptWhenBookmarkedOrOnAnExcludedShelf() {
        fun may(
            bookmarked: Boolean = false,
            shelves: Set<Long> = setOf(1),
            deleteBookmarked: Boolean = false,
            excluded: Set<String> = emptySet(),
        ) = animeMayDeleteAfterWatched(bookmarked, shelves, deleteBookmarked, excluded)
        assertTrue(may())
        assertFalse(may(bookmarked = true))
        assertTrue(may(bookmarked = true, deleteBookmarked = true))
        assertFalse(may(shelves = setOf(1, 2), excluded = setOf("2")))
        assertFalse(may(shelves = emptySet(), excluded = setOf("0")))
        assertFalse(may(bookmarked = true, deleteBookmarked = true, excluded = setOf("1")))
    }

    @Test
    fun deletingAShelfForgetsItsRules() {
        val rules = AnimeShelfRulePreferences(InMemoryPreferenceStore())
        rules.updateIncluded.set(setOf("1", "2"))
        rules.deleteExcluded.set(setOf("2"))
        rules.defaultShelf.set(2)
        rules.forgetShelf(2)
        assertEquals(setOf("1"), rules.updateIncluded.get())
        assertEquals(emptySet<String>(), rules.deleteExcluded.get())
        assertEquals(AnimeShelfRulePreferences.ASK_FOR_SHELF, rules.defaultShelf.get())
    }

    @Test
    fun updateErrorsAreGroupedByReason() {
        fun show(id: Long) = Anime(source = 1, url = "/$id", title = "Show $id", id = id)
        val log = animeUpdateErrorLog(listOf(show(1) to "Timeout", show(2) to "HTTP 404", show(3) to "Timeout"))
        assertEquals(
            "! Timeout\n    - Show 1\n      /1\n    - Show 3\n      /3\n\n" +
                "! HTTP 404\n    - Show 2\n      /2\n",
            log,
        )
    }
}
