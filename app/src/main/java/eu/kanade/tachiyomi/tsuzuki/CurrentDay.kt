package eu.kanade.tachiyomi.tsuzuki

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate

private const val CHECK_MS = 60_000L

/** Today's date, and the new one within a minute of midnight or of a change of time zone. */
internal fun currentDays(today: () -> LocalDate = { LocalDate.now() }): Flow<LocalDate> = flow {
    while (true) {
        emit(today())
        delay(CHECK_MS)
    }
}.distinctUntilChanged()

/** Whole minutes read on [day], from milliseconds per day. */
internal fun Map<LocalDate, Long>.minutesOn(day: LocalDate): Int = ((this[day] ?: 0L) / 60_000L).toInt()

/** Minutes read and listened to today, updated while reading and when the day changes. */
internal fun ReadingDays.minutesToday(dates: Flow<LocalDate> = currentDays()): Flow<Int> =
    combine(changes(), dates) { _, today -> days().minutesOn(today) }.distinctUntilChanged()
