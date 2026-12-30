package eu.kanade.tachiyomi.ui.manga.track

import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import org.junit.jupiter.api.Test

class TrackSelectableDatesTest {

    private val today = LocalDate(2026, 12, 31)

    private fun LocalDate.picked() = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

    @Test
    fun `today can be picked at any hour, tomorrow can't`() {
        val dates = TrackSelectableDates(start = true, startDate = null, finishDate = null, today = today)
        dates.isSelectableDate(today.picked()) shouldBe true
        dates.isSelectableDate(LocalDate(2027, 1, 1).picked()) shouldBe false
        dates.isSelectableYear(2027) shouldBe false
    }

    @Test
    fun `a book can be started and finished on the same day, but not finished before`() {
        val day = LocalDate(2026, 5, 10)
        val before = LocalDate(2026, 5, 9)
        val finish = TrackSelectableDates(start = false, startDate = day, finishDate = null, today = today)
        finish.isSelectableDate(day.picked()) shouldBe true
        finish.isSelectableDate(before.picked()) shouldBe false
        val start = TrackSelectableDates(start = true, startDate = null, finishDate = before, today = today)
        start.isSelectableDate(before.picked()) shouldBe true
        start.isSelectableDate(day.picked()) shouldBe false
    }
}
