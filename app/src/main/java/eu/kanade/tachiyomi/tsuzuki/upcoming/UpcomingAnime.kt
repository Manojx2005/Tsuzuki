package eu.kanade.tachiyomi.tsuzuki.upcoming

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeNextAiring
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking
import eu.kanade.tachiyomi.tsuzuki.anime.track.upcoming
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.entries.anime.model.Anime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * A library show's next episode in the Upcoming calendar. [episode] is only known from AniList; [estimated] marks a
 * date worked out from the show's earlier releases, which has no meaningful time of day.
 */
internal data class UpcomingAnime(
    val anime: Anime,
    val time: Long,
    val episode: Int? = null,
    val estimated: Boolean = false,
)

/** The next episode of every library show that has a known or likely date, earliest first. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeUpcomingAnime(library: AnimeLibraryStore, tracking: AnimeTracking): Flow<List<UpcomingAnime>> {
    // Watching saves progress all the time; only what the calendar shows or a new episode asks for a new look.
    val shows = library.observeLibrary().map { entries -> entries.map { it.anime } }
        .distinctUntilChangedBy { list ->
            list.map { listOf(it.id, it.title, it.thumbnailUrl, it.status, it.totalCount, it.lastUpdate) }
        }
    return combine(shows, tracking.airing.observe().distinctUntilChanged(), ::Pair)
        .mapLatest { (list, airing) ->
            val now = Clock.System.now()
            list.mapNotNull { show ->
                upcomingAnime(show, airing[show.id], now, TimeZone.currentSystemDefault()) {
                    library.getEpisodes(show.id).map { it.dateUpload }
                }
            }.sortedBy { it.time }
        }
        .flowOn(Dispatchers.IO)
}

/**
 * [anime]'s next episode after [now]: AniList's airing time, else the earliest date its source has set in the future,
 * else, for a show that is still running, an estimate from its [releases] (upload times, only asked for when needed).
 */
internal suspend fun upcomingAnime(
    anime: Anime,
    airing: AnimeNextAiring?,
    now: Instant,
    zone: TimeZone,
    releases: suspend () -> List<Long>,
): UpcomingAnime? {
    val millis = now.toEpochMilliseconds()
    airing.upcoming(millis)?.let { return UpcomingAnime(anime, it.airingAt, it.episode) }
    val dates = releases()
    dates.filter { it > millis }.minOrNull()?.let { return UpcomingAnime(anime, it) }
    if (anime.status != SAnime.ONGOING.toLong()) return null
    return predictedRelease(dates, now, zone)?.let { UpcomingAnime(anime, it, estimated = true) }
}

/**
 * The likely next release from the usual gap between the latest release days. Null without a pattern: fewer than
 * [MIN_RELEASE_DAYS] days (a whole season uploaded at once is one), gaps over [MAX_GAP_DAYS] days, or a show that
 * has already missed more than one release.
 */
internal fun predictedRelease(releases: List<Long>, now: Instant, zone: TimeZone): Long? {
    val latestByDay = releases.filter { it > 0 }
        .groupBy { releaseDate(it, zone).toEpochDays() }
        .mapValues { (_, times) -> times.max() }
    val days = latestByDay.keys.sortedDescending().take(RECENT_RELEASE_DAYS)
    if (days.size < MIN_RELEASE_DAYS) return null
    val gaps = days.zipWithNext { later, earlier -> later - earlier }.sorted()
    val gap = gaps[gaps.size / 2]
    if (gap > MAX_GAP_DAYS) return null
    val today = now.toLocalDateTime(zone).date.toEpochDays()
    val last = Instant.fromEpochMilliseconds(latestByDay.getValue(days.first()))
    return (1..MAX_MISSED_RELEASES + 1).map { last + (gap * it).days }
        .firstOrNull { it.toLocalDateTime(zone).date.toEpochDays() >= today }
        ?.toEpochMilliseconds()
}

/** Shows by the local day of their next episode, in time order. */
internal fun upcomingAnimeByDate(upcoming: List<UpcomingAnime>, zone: TimeZone): Map<LocalDate, List<UpcomingAnime>> =
    upcoming.sortedBy { it.time }.groupBy { releaseDate(it.time, zone) }

private fun releaseDate(time: Long, zone: TimeZone): LocalDate =
    Instant.fromEpochMilliseconds(time).toLocalDateTime(zone).date

private const val RECENT_RELEASE_DAYS = 8
private const val MIN_RELEASE_DAYS = 3
private const val MAX_GAP_DAYS = 31
private const val MAX_MISSED_RELEASES = 1
