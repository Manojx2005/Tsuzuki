package eu.kanade.tachiyomi.tsuzuki.anime.track

import eu.kanade.tachiyomi.data.track.TrackerManager
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.track.anime.model.AnimeTrack
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.floor

internal interface AnimeTrackerApi {
    suspend fun search(query: String): List<AnimeTrackSearch>
    suspend fun entry(track: AnimeTrack): AnimeTrack?
    suspend fun update(track: AnimeTrack, edit: AnimeTrackEdit): AnimeTrack

    /** True when [delete] can take the anime off the user's list on the service. */
    val canDelete: Boolean get() = false

    /** Removes the list entry of [track], which must come from [entry]. */
    suspend fun delete(track: AnimeTrack): Unit = throw UnsupportedOperationException()
}

/** The book trackers' ids, which `TrackerManager` doesn't name; the same as in Aniyomi backups. */
internal const val SHIKIMORI_ID = 4L
internal const val BANGUMI_ID = 5L

internal data class AnimeTrackSearch(
    val id: Long,
    val title: String,
    val totalEpisodes: Long,
    val url: String,
    val cover: String? = null,
    val malId: Long? = null,
) {
    fun track(animeId: Long, trackerId: Long) = AnimeTrack(
        animeId = animeId,
        syncId = trackerId,
        remoteId = id,
        title = title,
        remoteUrl = url,
        totalEpisodes = totalEpisodes,
        malId = malId,
    )
}

internal data class AnimeTrackEdit(
    val progress: Int? = null,
    val status: AnimeTrackStatus? = null,
    val score: Double? = null,
    val startDate: Long? = null,
    val finishDate: Long? = null,
    val isPrivate: Boolean? = null,
)

internal enum class AnimeTrackStatus(
    private val aniListId: Long,
    private val myAnimeListId: Long,
    private val bangumiId: Long,
    val aniListStatus: String,
    val myAnimeListStatus: String,
) {
    WATCHING(1, 1, 3, "CURRENT", "watching"),
    COMPLETED(2, 2, 2, "COMPLETED", "completed"),
    ON_HOLD(3, 3, 4, "PAUSED", "on_hold"),
    DROPPED(4, 4, 5, "DROPPED", "dropped"),
    PLANNING(5, 6, 1, "PLANNING", "plan_to_watch"),
    REWATCHING(6, 7, 6, "REPEATING", "watching"),
    ;

    fun idFor(trackerId: Long) = when (trackerId) {
        TrackerManager.ANILIST, TrackerManager.KITSU, SHIKIMORI_ID -> aniListId
        // Aniyomi's numbers, so its backups restore; "rewatching" exists only here.
        BANGUMI_ID -> bangumiId
        else -> myAnimeListId
    }

    companion object {
        fun of(trackerId: Long, id: Long): AnimeTrackStatus? = entries.firstOrNull { it.idFor(trackerId) == id }
    }
}

internal fun nextAnimeTrackProgress(remote: AnimeTrack, seenNumber: Double): Int? {
    if (!seenNumber.isFinite() || seenNumber < 1.0) return null
    val maximum = remote.totalEpisodes.takeIf { it > 0 } ?: Int.MAX_VALUE.toLong()
    val candidate = floor(seenNumber).toLong().coerceAtMost(maximum).coerceAtMost(Int.MAX_VALUE.toLong())
    return candidate.toInt().takeIf { it > remote.lastEpisodeSeen }
}

/**
 * What watching up to [seenNumber] changes on [remote], or null when the service is already there: the progress, and
 * the status (completed on the last episode of a known total, watching from any other list). A number past the total
 * never completes: the source then counts on from an earlier season. [today] is the start or finish date for the
 * first or last episode; null leaves the dates alone.
 */
internal fun watchedAnimeEdit(remote: AnimeTrack, seenNumber: Double, today: Long? = null): AnimeTrackEdit? {
    val progress = nextAnimeTrackProgress(remote, seenNumber) ?: return null
    val current = AnimeTrackStatus.of(remote.syncId, remote.status)
    val status = when {
        current == AnimeTrackStatus.COMPLETED -> null
        remote.totalEpisodes > 0 && floor(seenNumber).toLong() == remote.totalEpisodes -> AnimeTrackStatus.COMPLETED
        current == AnimeTrackStatus.WATCHING || current == AnimeTrackStatus.REWATCHING -> null
        else -> AnimeTrackStatus.WATCHING
    }
    return AnimeTrackEdit(
        progress = progress,
        status = status,
        startDate = today.takeIf { progress == 1 && remote.startDate == 0L },
        finishDate = today.takeIf { status == AnimeTrackStatus.COMPLETED && remote.finishDate == 0L },
    )
}

/**
 * A change made by hand, completed the way the book trackers do: new progress also moves the status, and "completed"
 * also fills in the episodes when the total is known. Null when nothing is left to send.
 */
internal fun AnimeTrackEdit.resolveFor(latest: AnimeTrack, today: Long? = null): AnimeTrackEdit? {
    val resolved = when {
        progress != null -> {
            val watched = watchedAnimeEdit(latest, progress.toDouble(), today)
            copy(
                progress = watched?.progress,
                status = status ?: watched?.status,
                startDate = startDate ?: watched?.startDate,
                finishDate = finishDate ?: watched?.finishDate,
            )
        }
        status == AnimeTrackStatus.COMPLETED ->
            copy(progress = nextAnimeTrackProgress(latest, latest.totalEpisodes.toDouble()))
        else -> this
    }
    return resolved.takeUnless { it == AnimeTrackEdit() }
}

/**
 * The last episode watched without a gap, from episode 1; an episode counts once, whichever group it came from. An
 * unwatched or missing number ends the run, so a list that starts at 13 counts as nothing.
 */
internal fun continuousWatchedNumber(episodes: List<Episode>): Double {
    var last = 0.0
    val numbered = episodes
        .filter { it.episodeNumber.isFinite() && it.episodeNumber >= 1.0 }
        .groupBy(Episode::episodeNumber)
        .toSortedMap()
    for ((number, versions) in numbered) {
        if (number >= floor(last) + 2 || versions.none(Episode::seen)) break
        last = number
    }
    return last
}

/**
 * The episodes [remote] has as watched that are not yet watched here, from every group. None when the list counts on
 * past the entry's last episode: it then covers more than one season, and the entry's numbers may mean other episodes.
 */
internal fun episodesWatchedOnTracker(remote: AnimeTrack, episodes: List<Episode>): List<Episode> {
    val numbered = episodes.filter { it.episodeNumber.isFinite() && it.episodeNumber >= 0.0 }
    val severalSeasons = remote.totalEpisodes > 0 &&
        numbered.any { floor(it.episodeNumber).toLong() > remote.totalEpisodes }
    if (remote.lastEpisodeSeen < 1.0 || severalSeasons) return emptyList()
    return numbered.filter { !it.seen && it.episodeNumber <= remote.lastEpisodeSeen }
}

internal fun LocalDate.toTrackDate(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.toTrackLocalDate(): LocalDate? =
    takeIf { it != 0L }?.let { Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate() }
