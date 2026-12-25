package eu.kanade.tachiyomi.tsuzuki.anime

import eu.kanade.tachiyomi.animesource.model.SAnime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import kotlin.random.Random

class AnimeLibraryOptionsTest {
    private fun anime(id: Long, title: String, total: Long, seen: Long, added: Long = id) =
        Anime(source = 1, url = "/$id", title = title, id = id, totalCount = total, seenCount = seen, dateAdded = added)

    private val fresh = anime(1, "beta", total = 3, seen = 0).copy(status = SAnime.COMPLETED.toLong())
    private val started = anime(2, "Alpha", total = 4, seen = 2)
    private val done = anime(3, "gamma", total = 2, seen = 2).copy(status = SAnime.ONGOING.toLong())
    private val empty = anime(4, "delta", total = 0, seen = 0)
    private val all = listOf(fresh, started, done, empty)

    private fun ids(options: AnimeLibraryOptions, saved: Set<Long> = emptySet()) =
        applyAnimeLibraryOptions(all, options, saved).map { it.id }

    @Test
    fun sortsByTitleIgnoringCaseAndCanReverse() {
        assertEquals(listOf(2L, 1L, 4L, 3L), ids(AnimeLibraryOptions()))
        assertEquals(listOf(3L, 4L, 1L, 2L), ids(AnimeLibraryOptions(descending = true)))
    }

    @Test
    fun sortsByUnwatchedThenTitle() {
        // Unwatched: fresh 3, started 2, done 0, empty 0 (ties fall back to title).
        assertEquals(listOf(4L, 3L, 2L, 1L), ids(AnimeLibraryOptions(sort = AnimeLibrarySort.UNWATCHED)))
    }

    @Test
    fun triStateFilters() {
        assertEquals(listOf(2L, 1L), ids(AnimeLibraryOptions(unwatched = TriState.ENABLED_IS)))
        assertEquals(listOf(2L, 3L), ids(AnimeLibraryOptions(started = TriState.ENABLED_IS)))
        assertEquals(listOf(1L, 4L), ids(AnimeLibraryOptions(started = TriState.ENABLED_NOT)))
        assertEquals(listOf(1L), ids(AnimeLibraryOptions(completed = TriState.ENABLED_IS)))
        assertEquals(listOf(2L, 4L, 3L), ids(AnimeLibraryOptions(completed = TriState.ENABLED_NOT)))
        assertEquals(listOf(3L), ids(AnimeLibraryOptions(downloaded = TriState.ENABLED_IS), saved = setOf(3L)))
        val tracked =
            applyAnimeLibraryOptions(all, AnimeLibraryOptions(tracked = TriState.ENABLED_NOT), emptySet(), setOf(1L))
        assertEquals(listOf(2L, 4L, 3L), tracked.map { it.id })
    }

    @Test
    fun hasFiltersOnlyWhenOneIsSet() {
        assertFalse(AnimeLibraryOptions(sort = AnimeLibrarySort.DATE_ADDED).hasFilters)
        assertTrue(AnimeLibraryOptions(started = TriState.ENABLED_NOT).hasFilters)
    }

    private fun sorted(options: AnimeLibraryOptions, extras: AnimeLibraryExtras = AnimeLibraryExtras()) =
        applyAnimeLibraryOptions(all, options, emptySet(), extras = extras).map { it.id }

    @Test
    fun showsWithoutAnAiringTimeComeLastInBothDirections() {
        val extras = AnimeLibraryExtras(nextAiring = mapOf(1L to 300L, 3L to 100L))
        val options = AnimeLibraryOptions(sort = AnimeLibrarySort.NEXT_AIRING)
        assertEquals(listOf(3L, 1L, 2L, 4L), sorted(options, extras))
        assertEquals(listOf(1L, 3L, 2L, 4L), sorted(options.copy(descending = true), extras))
    }

    @Test
    fun showsWithoutAScoreComeLastInBothDirections() {
        val extras = AnimeLibraryExtras(scores = mapOf(4L to 9.0, 2L to 6.5))
        val options = AnimeLibraryOptions(sort = AnimeLibrarySort.TRACKER_SCORE)
        assertEquals(listOf(2L, 4L, 1L, 3L), sorted(options, extras))
        assertEquals(listOf(4L, 2L, 1L, 3L), sorted(options.copy(descending = true), extras))
    }

    @Test
    fun randomOrderBelongsToItsSeed() {
        val options = AnimeLibraryOptions(sort = AnimeLibrarySort.RANDOM, randomSeed = 7)
        val order = sorted(options)
        assertEquals(setOf(1L, 2L, 3L, 4L), order.toSet())
        assertEquals(order, sorted(options))
        assertEquals(order, sorted(options.copy(descending = true)))
        // Filtering keeps the order of what is left.
        val filtered = applyAnimeLibraryOptions(all.filter { it.id != 2L }, options, emptySet()).map { it.id }
        assertEquals(order - 2L, filtered)
        assertTrue((0..20).map { sorted(options.copy(randomSeed = it)) }.distinct().size > 1)
    }

    @Test
    fun scoresAreTheMeanOfSignedInTrackersThatGaveOne() {
        val tracks = listOf(
            AnimeTrackSummary(animeId = 1, trackerId = 1, score = 8.0),
            AnimeTrackSummary(animeId = 1, trackerId = 2, score = 6.0),
            AnimeTrackSummary(animeId = 1, trackerId = 3, score = 1.0),
            AnimeTrackSummary(animeId = 2, trackerId = 1, score = 0.0),
            AnimeTrackSummary(animeId = 3, trackerId = 1, score = 0.0),
            AnimeTrackSummary(animeId = 3, trackerId = 2, score = 9.0),
        )
        assertEquals(mapOf(1L to 7.0, 3L to 9.0), meanAnimeScores(tracks, trackers = setOf(1, 2)))
    }

    @Test
    fun filtersBookmarkedEpisodes() {
        val shows = listOf(fresh, started.copy(bookmarkCount = 2))
        fun filter(state: TriState) =
            applyAnimeLibraryOptions(shows, AnimeLibraryOptions(bookmarked = state), emptySet()).map { it.id }
        assertEquals(listOf(2L), filter(TriState.ENABLED_IS))
        assertEquals(listOf(1L), filter(TriState.ENABLED_NOT))
        assertTrue(AnimeLibraryOptions(bookmarked = TriState.ENABLED_IS).hasFilters)
    }

    @Test
    fun trackerFiltersIncludeAnyAndExcludeAlways() {
        val extras = AnimeLibraryExtras(trackerIds = mapOf(1L to setOf(10L), 2L to setOf(10L, 20L), 3L to setOf(20L)))
        fun filter(vararg states: Pair<Long, TriState>) =
            sorted(AnimeLibraryOptions(trackers = mapOf(*states)), extras).toSet()
        assertEquals(setOf(1L, 2L), filter(10L to TriState.ENABLED_IS, 20L to TriState.DISABLED))
        assertEquals(setOf(1L, 2L, 3L), filter(10L to TriState.ENABLED_IS, 20L to TriState.ENABLED_IS))
        assertEquals(setOf(1L), filter(10L to TriState.ENABLED_IS, 20L to TriState.ENABLED_NOT))
        assertEquals(setOf(1L, 4L), filter(10L to TriState.DISABLED, 20L to TriState.ENABLED_NOT))
        assertTrue(AnimeLibraryOptions(trackers = mapOf(10L to TriState.ENABLED_NOT)).hasFilters)
        assertFalse(AnimeLibraryOptions(trackers = mapOf(10L to TriState.DISABLED)).hasFilters)
    }

    @Test
    fun randomSortKeepsItsOrderForTwoThousandAnimeWithFiftyThousandEpisodes() {
        val episodes = List(50_000) { index ->
            Episode(id = index.toLong(), animeId = (index % 2000).toLong(), url = "/$index", name = "Episode $index")
        }.groupingBy { it.animeId }.eachCount()
        val shows = List(2000) { index ->
            val id = index.toLong()
            anime(id, "Show $id", episodes.getValue(id).toLong(), seen = 0)
        }
        val seed = 7
        var oldKeys = 0
        val beforeStart = System.nanoTime()
        val before = shows.sortedBy {
            oldKeys++
            Random(seed * 1_000_003L + it.id).nextLong()
        }
        val beforeMs = (System.nanoTime() - beforeStart) / 1_000_000.0
        val afterStart = System.nanoTime()
        val after = applyAnimeLibraryOptions(
            shows,
            AnimeLibraryOptions(sort = AnimeLibrarySort.RANDOM, randomSeed = seed),
            emptySet(),
        )
        val afterMs = (System.nanoTime() - afterStart) / 1_000_000.0

        assertEquals(before, after)
        assertEquals(50_000L, after.sumOf { it.totalCount })
        assertTrue(oldKeys > shows.size)
        println("2000 anime random sort: $oldKeys -> ${shows.size} keys, $beforeMs ms -> $afterMs ms")
    }
}
