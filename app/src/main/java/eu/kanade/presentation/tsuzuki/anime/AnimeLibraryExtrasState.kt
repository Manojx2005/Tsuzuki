package eu.kanade.presentation.tsuzuki.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryExtras
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeUpdateEpisode
import eu.kanade.tachiyomi.tsuzuki.anime.meanAnimeScores
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking
import eu.kanade.tachiyomi.tsuzuki.anime.track.upcoming
import kotlinx.coroutines.flow.flowOf
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Tracker entries, mean scores over the signed-in [trackers] and, while the library is sorted by it ([airing]), each
 * show's next airing time: AniList's when it has one, else the earliest episode the source dates in the future.
 */
@Composable
internal fun rememberAnimeLibraryExtras(
    store: AnimeLibraryStore,
    trackers: List<Tracker>,
    airing: Boolean,
): AnimeLibraryExtras {
    val tracks by remember { store.observeTrackSummaries() }.collectAsState(emptyList())
    val now = remember(airing) { System.currentTimeMillis() }
    val aniList by remember { Injekt.get<AnimeTracking>().airing.observe() }.collectAsState(emptyMap())
    val dated by remember(airing) {
        if (airing) store.observeAiringEpisodes(now, Long.MAX_VALUE) else flowOf(emptyList<AnimeUpdateEpisode>())
    }.collectAsState(emptyList())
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
