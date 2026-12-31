package eu.kanade.tachiyomi.tsuzuki.track

import androidx.compose.material3.SelectableDates
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** When the chapters that are sent to a tracker were read: the first and the last of them. */
data class ReadDays(val first: Long, val last: Long) {
    companion object {
        fun now() = System.currentTimeMillis().let { ReadDays(it, it) }
    }
}

/**
 * The start of the day [isoDate] names, here. A tracker sends a day as midnight in UTC; read as a moment it is the day
 * before in America, and each sync would send that day back and move the date again.
 */
internal fun trackerDay(isoDate: String?, zone: TimeZone = TimeZone.currentSystemDefault()): Long {
    val day = isoDate?.substringBefore('T')?.let(LocalDate.Formats.ISO::parseOrNull) ?: return 0L
    return day.atStartOfDayIn(zone).toEpochMilliseconds()
}

/**
 * The days that can be chosen as start or finish of a book. The picker names a day by its midnight in UTC, while the
 * saved dates are moments here, so only whole days are compared. A date of 0 is not set.
 */
internal class TrackSelectableDates(
    start: Boolean,
    startDate: Long,
    finishDate: Long,
    now: Long = System.currentTimeMillis(),
    zone: TimeZone = TimeZone.currentSystemDefault(),
) : SelectableDates {

    private val today = dayOf(now, zone)
    private val earliest = startDate.takeIf { !start && it > 0 }?.let { dayOf(it, zone) }
    private val latest = finishDate.takeIf { start && it > 0 }?.let { minOf(dayOf(it, zone), today) } ?: today

    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val day = dayOf(utcTimeMillis, TimeZone.UTC)
        return (earliest == null || day >= earliest) && day <= latest
    }

    override fun isSelectableYear(year: Int) = (earliest == null || year >= earliest.year) && year <= latest.year

    private fun dayOf(time: Long, zone: TimeZone) = Instant.fromEpochMilliseconds(time).toLocalDateTime(zone).date
}
