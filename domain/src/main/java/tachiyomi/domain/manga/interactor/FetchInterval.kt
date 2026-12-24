package tachiyomi.domain.manga.interactor

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaUpdate
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class FetchInterval(
    private val getChaptersByMangaId: GetChaptersByMangaId,
) {

    /**
     * Works out the entry's fetch interval and the next day to check it for new chapters.
     *
     * @param foundRelease whether the check that led here found new chapters.
     */
    suspend fun toMangaUpdate(
        manga: Manga,
        dateTime: LocalDateTime,
        timeZone: TimeZone,
        window: Pair<Long, Long>,
        foundRelease: Boolean = false,
    ): MangaUpdate {
        val today = dateTime.date
        val currentWindow = if (window.first == 0L && window.second == 0L) {
            getWindow(Clock.System.now().toLocalDateTime(timeZone).date, timeZone)
        } else {
            window
        }
        val schedule = if (manga.fetchInterval < 0) {
            // The check that found a release is the entry's last update
            val lastUpdate = manga.lastUpdate.takeIf { it > 0L && !foundRelease }?.toLocalDate(timeZone)
            ReleaseSchedule.fixed(-manga.fetchInterval, lastUpdate ?: today)
        } else {
            val chapters = getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true)
            ReleaseSchedule.estimate(chapters, timeZone, today)
        }

        return MangaUpdate(
            id = manga.id,
            nextUpdate = schedule.nextUpdate(manga.nextUpdate, today, timeZone, currentWindow, foundRelease),
            fetchInterval = if (manga.fetchInterval < 0) manga.fetchInterval else schedule.interval,
        )
    }

    fun getWindow(localDateTime: LocalDate, timeZone: TimeZone): Pair<Long, Long> =
        releaseWindow(localDateTime, timeZone)

    companion object {
        const val MAX_INTERVAL = 28
    }
}

/** The day to check next: [expected] while it is still due, else worked out from this schedule. Shared with anime. */
internal fun ReleaseSchedule.nextUpdate(
    expected: Long,
    today: LocalDate,
    timeZone: TimeZone,
    window: Pair<Long, Long>,
    foundRelease: Boolean,
): Long {
    // A release on or after the expected day means the next one is counted from it instead
    val isAwaitingRelease = expected in window.first..window.second + 1 &&
        (lastRelease == null || lastRelease < expected.toLocalDate(timeZone))
    return when {
        foundRelease -> nextCheckAfterRelease(today).atStartOfDayIn(timeZone).toEpochMilliseconds()
        isAwaitingRelease -> expected
        else -> nextCheck(today).atStartOfDayIn(timeZone).toEpochMilliseconds()
    }
}

private fun Long.toLocalDate(timeZone: TimeZone) = Instant.fromEpochMilliseconds(this).toLocalDateTime(timeZone).date

/**
 * Tsuzuki: the same for a show, which has no interval of the user's own. [uploads] and [fetches] are the dates of its
 * episodes and [expected] is the next update worked out before, all in milliseconds with 0 for unknown.
 *
 * @return the days between releases and the next day to check.
 */
fun episodeFetchInterval(
    uploads: List<Long>,
    fetches: List<Long>,
    expected: Long,
    foundRelease: Boolean,
    now: Instant,
    timeZone: TimeZone,
): Pair<Int, Long> {
    val today = now.toLocalDateTime(timeZone).date
    val schedule = ReleaseSchedule.estimate(uploads, fetches, timeZone, today)
    val window = releaseWindow(today, timeZone)
    return schedule.interval to schedule.nextUpdate(expected, today, timeZone, window, foundRelease)
}

private fun releaseWindow(day: LocalDate, timeZone: TimeZone): Pair<Long, Long> {
    val today = day.atStartOfDayIn(timeZone)
    val lowerBound = today - GRACE_PERIOD.days
    val upperBound = today + GRACE_PERIOD.days
    return Pair(lowerBound.toEpochMilliseconds(), upperBound.toEpochMilliseconds())
}

private const val GRACE_PERIOD = 1L
