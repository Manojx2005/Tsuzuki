package eu.kanade.tachiyomi.tsuzuki.anime

import eu.kanade.tachiyomi.animesource.model.SAnime
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getEnum
import tachiyomi.domain.entries.anime.model.Anime
import kotlin.random.Random

/** AP8: the anime library's sort fields, as the book library's sort tab. */
internal enum class AnimeLibrarySort {
    TITLE,
    LAST_WATCHED,
    LATEST_EPISODE,
    UNWATCHED,
    DATE_ADDED,
    TOTAL_EPISODES,
    NEXT_AIRING,
    TRACKER_SCORE,
    RANDOM,
}

/** The book library's display modes: comfortable grid, compact grid (title on the cover), cover only, list. */
internal enum class AnimeLibraryDisplay { GRID, COMPACT, COVER_ONLY, LIST }

internal data class AnimeLibraryOptions(
    val sort: AnimeLibrarySort = AnimeLibrarySort.TITLE,
    val descending: Boolean = false,
    val downloaded: TriState = TriState.DISABLED,
    val unwatched: TriState = TriState.DISABLED,
    val started: TriState = TriState.DISABLED,
    val completed: TriState = TriState.DISABLED,
    val tracked: TriState = TriState.DISABLED,
    val display: AnimeLibraryDisplay = AnimeLibraryDisplay.GRID,
    val bookmarked: TriState = TriState.DISABLED,
    /** One filter per signed-in tracker; only used, instead of [tracked], when there is more than one. */
    val trackers: Map<Long, TriState> = emptyMap(),
    val randomSeed: Int = 0,
) {
    val hasFilters: Boolean
        get() = (listOf(downloaded, unwatched, started, completed, tracked, bookmarked) + trackers.values)
            .any { it != TriState.DISABLED }
}

/** One tracker entry of a library show; [score] is out of 10, 0 when none is given. */
internal data class AnimeTrackSummary(val animeId: Long, val trackerId: Long, val score: Double)

/** What the library sorts and filters by that is not on the show itself, by show id. A missing id has no value. */
internal data class AnimeLibraryExtras(
    val nextAiring: Map<Long, Long> = emptyMap(),
    val scores: Map<Long, Double> = emptyMap(),
    val trackerIds: Map<Long, Set<Long>> = emptyMap(),
)

/** Each show's mean score over [trackers], leaving out entries without a score (every anime tracker stores 0-10). */
internal fun meanAnimeScores(tracks: List<AnimeTrackSummary>, trackers: Set<Long>): Map<Long, Double> =
    tracks.filter { it.trackerId in trackers && it.score > 0 }
        .groupBy(AnimeTrackSummary::animeId)
        .mapValues { (_, entries) -> entries.sumOf { it.score } / entries.size }

private fun TriState.accepts(value: Boolean): Boolean = when (this) {
    TriState.DISABLED -> true
    TriState.ENABLED_IS -> value
    TriState.ENABLED_NOT -> !value
}

/** The book library's tracker filter: any excluded tracker hides a show, any included one shows it. */
private fun Map<Long, TriState>.accept(trackerIds: Set<Long>): Boolean {
    val included = filterValues { it == TriState.ENABLED_IS }.keys
    return trackerIds.none { this[it] == TriState.ENABLED_NOT } &&
        (included.isEmpty() || trackerIds.any { it in included })
}

/**
 * Filters then sorts [anime] like the book library: [saved] holds anime with at least one saved episode.
 * Completed uses the source's series status. Started means at least one episode watched. Shows without an airing time
 * or a score come last in both directions; the random order only changes with its seed.
 */
internal fun applyAnimeLibraryOptions(
    anime: List<Anime>,
    options: AnimeLibraryOptions,
    saved: Set<Long>,
    tracked: Set<Long> = emptySet(),
    extras: AnimeLibraryExtras = AnimeLibraryExtras(),
): List<Anime> {
    val filtered = anime.filter {
        val unwatched = it.totalCount - it.seenCount
        options.downloaded.accepts(it.id in saved) &&
            options.unwatched.accepts(unwatched > 0) &&
            options.started.accepts(it.seenCount > 0) &&
            options.completed.accepts(it.status == SAnime.COMPLETED.toLong()) &&
            options.tracked.accepts(it.id in tracked) &&
            options.bookmarked.accepts(it.bookmarkCount > 0) &&
            options.trackers.accept(extras.trackerIds[it.id].orEmpty())
    }
    val byTitle = compareBy<Anime, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
    val primary: Comparator<Anime> = when (options.sort) {
        AnimeLibrarySort.TITLE -> byTitle
        AnimeLibrarySort.LAST_WATCHED -> compareBy { it.lastSeen }
        AnimeLibrarySort.LATEST_EPISODE -> compareBy { it.latestUpload }
        AnimeLibrarySort.UNWATCHED -> compareBy { it.totalCount - it.seenCount }
        AnimeLibrarySort.DATE_ADDED -> compareBy { it.dateAdded }
        AnimeLibrarySort.TOTAL_EPISODES -> compareBy { it.totalCount }
        AnimeLibrarySort.NEXT_AIRING -> compareBy { extras.nextAiring[it.id] }
        AnimeLibrarySort.TRACKER_SCORE -> compareBy { extras.scores[it.id] }
        // A number per show rather than a shuffled list, so filtering or searching never deals the rest again.
        AnimeLibrarySort.RANDOM -> {
            val keys = filtered.associate { it.id to Random(options.randomSeed * 1_000_003L + it.id).nextLong() }
            compareBy { keys.getValue(it.id) }
        }
    }
    val ordered = if (options.descending && options.sort != AnimeLibrarySort.RANDOM) primary.reversed() else primary
    val missingLast = compareBy<Anime> {
        when (options.sort) {
            AnimeLibrarySort.NEXT_AIRING -> it.id !in extras.nextAiring
            AnimeLibrarySort.TRACKER_SCORE -> it.id !in extras.scores
            else -> false
        }
    }
    return filtered.sortedWith(missingLast.then(ordered).then(byTitle))
}

/** The saved options (one preference each, so a later field never resets the others). */
internal class AnimeLibraryOptionPreferences(private val store: PreferenceStore) {
    val sort = store.getEnum("tsuzuki_anime_library_sort", AnimeLibrarySort.TITLE)
    val descending = store.getBoolean("tsuzuki_anime_library_sort_desc", false)
    val downloaded = store.getEnum("tsuzuki_anime_library_filter_downloaded", TriState.DISABLED)
    val unwatched = store.getEnum("tsuzuki_anime_library_filter_unwatched", TriState.DISABLED)
    val started = store.getEnum("tsuzuki_anime_library_filter_started", TriState.DISABLED)
    val completed = store.getEnum("tsuzuki_anime_library_filter_completed", TriState.DISABLED)
    val tracked = store.getEnum("tsuzuki_anime_library_filter_tracked", TriState.DISABLED)
    val bookmarked = store.getEnum("tsuzuki_anime_library_filter_bookmarked", TriState.DISABLED)
    val display = store.getEnum("tsuzuki_anime_library_display", AnimeLibraryDisplay.GRID)
    val randomSeed = store.getInt("tsuzuki_anime_library_random_seed", 0)

    fun tracker(id: Long) = store.getEnum("tsuzuki_anime_library_filter_tracked_$id", TriState.DISABLED)
}
