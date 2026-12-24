package eu.kanade.tachiyomi.tsuzuki.track

import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.EnhancedTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import tachiyomi.domain.track.interactor.GetTracks

/**
 * Whether adding a title to the library opens its tracking sheet (P3.1a): the setting is on, the user is signed in to a
 * service of the sheet that is linked by hand ([signedIn]), and none of those is linked yet ([linked]).
 */
internal fun offersTracking(enabled: Boolean, signedIn: Set<Long>, linked: Set<Long>): Boolean =
    enabled && signedIn.isNotEmpty() && linked.none { it in signedIn }

/** [offersTracking] for a book just added. Komga and the like link themselves, so they are not worth asking for. */
internal suspend fun offersBookTracking(
    mangaId: Long,
    isNovel: Boolean,
    preferences: TrackPreferences,
    trackers: TrackerManager,
    getTracks: GetTracks,
): Boolean {
    if (!preferences.trackOnAddingToLibrary.get()) return false
    val signedIn = if (isNovel) trackers.loggedInNovelTrackers() else trackers.loggedInMangaTrackers()
    return offersTracking(
        enabled = true,
        signedIn = signedIn.filter { it !is EnhancedTracker }.mapTo(hashSetOf()) { it.id },
        linked = getTracks.await(mangaId).mapTo(hashSetOf()) { it.trackerId },
    )
}
