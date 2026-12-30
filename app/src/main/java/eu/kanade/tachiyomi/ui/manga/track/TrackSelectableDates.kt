package eu.kanade.tachiyomi.ui.manga.track

import androidx.compose.material3.SelectableDates
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * The days a reading date can be set to: not in the future, and never a finish before the start. The date picker gives
 * a day as its midnight in UTC, while the other dates are days in the reader's time zone.
 */
internal class TrackSelectableDates(
    start: Boolean,
    startDate: LocalDate?,
    finishDate: LocalDate?,
    today: LocalDate,
) : SelectableDates {

    private val earliest = startDate.takeUnless { start }
    private val latest = finishDate?.takeIf { start }?.coerceAtMost(today) ?: today

    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val date = Instant.fromEpochMilliseconds(utcTimeMillis).toLocalDateTime(TimeZone.UTC).date
        return (earliest == null || date >= earliest) && date <= latest
    }

    override fun isSelectableYear(year: Int): Boolean =
        (earliest == null || year >= earliest.year) && year <= latest.year
}
