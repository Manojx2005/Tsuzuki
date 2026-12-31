package eu.kanade.presentation.tsuzuki.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryExtras
import eu.kanade.tachiyomi.tsuzuki.anime.meanAnimeScores
import eu.kanade.tachiyomi.tsuzuki.anime.track.upcoming

/**
 * Tracker entries, mean scores over the signed-in [trackers] and, while the library is sorted by it ([airing]), each
 * show's next airing time: AniList's when it has one, else the earliest episode the source dates in the future.
 */
@Composable
internal fun rememberAnimeLibraryExtras(
    content: AnimeLibraryContent?,
    trackers: List<Tracker>,
    airing: Boolean,
): AnimeLibraryExtras {
    val now = remember(airing) { System.currentTimeMillis() }
    val tracks = content?.tracks.orEmpty()
    val aniList = content?.aniList.orEmpty()
    val dated = content?.dated.orEmpty()
    return remember(tracks, trackers, airing, aniList, dated) {
        val fromSource = dated.groupBy { it.animeId }.mapValues { (_, episodes) -> episodes.minOf { it.timestamp } }
        val fromAniList = aniList.mapNotNull { (id, next) -> next.upcoming(now)?.let { id to it.airingAt } }.toMap()
        AnimeLibraryExtras(
            nextAiring = if (airing) fromSource + fromAniList else emptyMap(),
            scores = meanAnimeScores(tracks, trackers.mapTo(hashSetOf()) { it.id }),
            trackerIds = tracks.groupBy({ it.animeId }, { it.trackerId }).mapValues { (_, ids) -> ids.toSet() },
        )
    }
}
