package eu.kanade.tachiyomi.tsuzuki.track

import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.model.toDomainTrack
import eu.kanade.tachiyomi.data.track.Tracker
import tachiyomi.domain.track.model.Track

/**
 * Sends [chapterNumber] as the last chapter read and returns the track to save. When the tracker is already that far,
 * as after reading elsewhere, nothing is sent and its own state is returned: progress never goes down.
 */
internal suspend fun Tracker.raiseProgress(track: Track, chapterNumber: Double): Track {
    val remote = refresh(track.toDbTrack()).toDomainTrack(idRequired = true)!!
    if (remote.lastChapterRead >= chapterNumber) return remote
    val raised = remote.copy(lastChapterRead = chapterNumber).toDbTrack()
    // Trackers change this track, such as its status, and those changes are saved too
    update(raised, true)
    return raised.toDomainTrack(idRequired = true)!!
}
