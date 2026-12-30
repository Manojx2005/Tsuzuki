package eu.kanade.tachiyomi.tsuzuki.track

import eu.kanade.domain.track.model.toDbTrack
import eu.kanade.domain.track.model.toDomainTrack
import eu.kanade.tachiyomi.data.track.Tracker
import tachiyomi.domain.track.model.Track
import eu.kanade.tachiyomi.data.database.models.Track as DbTrack

/**
 * Sends [chapterNumber] as the last chapter read and returns the track to save. When the tracker is already that far,
 * as after reading elsewhere, nothing is sent and its own state is returned: progress never goes down.
 * The start and finish date are the days of reading in [days], which can be before today when the phone was offline.
 */
internal suspend fun Tracker.raiseProgress(
    track: Track,
    chapterNumber: Double,
    days: ReadDays = ReadDays.now(),
): Track {
    val remote = refresh(track.toDbTrack()).toDomainTrack(idRequired = true)!!
    if (remote.lastChapterRead >= chapterNumber) return remote
    val raised = remote.copy(lastChapterRead = chapterNumber).toDbTrack()
    if (supportsReadingDates) {
        raised.setStartDate(this, remote.lastChapterRead, days.first)
        val finishes = remote.totalChapters > 0 && chapterNumber.toLong() == remote.totalChapters
        if (finishes && remote.status != getCompletionStatus()) raised.finished_reading_date = days.last
    }
    // Trackers change this track, such as its status, and those changes are saved too
    update(raised, true)
    return raised.toDomainTrack(idRequired = true)!!
}

/** Sets the last chapter by hand. The first one starts the book today, unless it has a start date or is read again. */
internal suspend fun Tracker.setLastChapterByHand(track: Track, chapterNumber: Int) {
    val sent = track.toDbTrack()
    if (supportsReadingDates && chapterNumber > 0) sent.setStartDate(this, track.lastChapterRead, ReadDays.now().first)
    setRemoteLastChapterRead(sent, chapterNumber)
}

private fun DbTrack.setStartDate(tracker: Tracker, lastChapterBefore: Double, day: Long) {
    if (lastChapterBefore > 0 || started_reading_date > 0 || status == tracker.getRereadingStatus()) return
    started_reading_date = day
}

/**
 * Sends the progress of a book that was just linked and returns the track with it. Trackers finish a book that is read
 * to the end, so the status and finish date they set are kept: a later update would otherwise send the old ones.
 */
internal suspend fun Tracker.sendLocalProgress(track: Track, chapterNumber: Double): Track {
    val sent = track.copy(lastChapterRead = chapterNumber).toDbTrack()
    setRemoteLastChapterRead(sent, chapterNumber.toInt())
    return track.copy(
        lastChapterRead = chapterNumber,
        status = sent.status,
        finishDate = sent.finished_reading_date,
    )
}
