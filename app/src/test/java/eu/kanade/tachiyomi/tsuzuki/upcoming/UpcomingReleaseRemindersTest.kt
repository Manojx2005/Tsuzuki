package eu.kanade.tachiyomi.tsuzuki.upcoming

import kotlinx.datetime.TimeZone
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import kotlin.time.Instant

class UpcomingReleaseRemindersTest {
    private val zone = TimeZone.of("Asia/Tokyo")
    private val forecast = Instant.parse("2026-11-08T15:00:00Z").toEpochMilliseconds()

    @Test
    fun `reminders are off by default and scoped to the selected book`() {
        val preferences = InMemoryPreferenceStore()
        val reminders = UpcomingReminderPreferences(preferences)
        assertTrue(reminders.enabled.get().isEmpty())
        reminders.setEnabled(7, true)
        reminders.setEnabled(42, true)
        reminders.setEnabled(7, false)
        assertFalse("7" in UpcomingReminderPreferences(preferences).enabled.get())
        assertTrue("42" in UpcomingReminderPreferences(preferences).enabled.get())
    }

    @Test
    fun `scheduled work only delivers on the current estimate day`() {
        val before = Instant.parse("2026-11-08T14:59:00Z")
        val laterThatDay = Instant.parse("2026-11-09T11:00:00Z")
        val after = Instant.parse("2026-11-09T15:00:00Z")
        assertTrue(shouldScheduleUpcomingRelease(forecast, 0, before, zone))
        assertFalse(shouldDeliverUpcomingRelease(forecast, forecast, 0, before, zone))
        assertTrue(shouldDeliverUpcomingRelease(forecast, forecast, 0, laterThatDay, zone))
        assertFalse(shouldDeliverUpcomingRelease(forecast, forecast - 1, 0, laterThatDay, zone))
        assertFalse(shouldDeliverUpcomingRelease(forecast, forecast, 0, after, zone))
        assertFalse(shouldScheduleUpcomingRelease(forecast, 0, after, zone))
        assertFalse(shouldScheduleUpcomingRelease(0, 0, before, zone))
    }

    @Test
    fun `a revised time on the same date cannot repeat a delivered reminder`() {
        val today = Instant.parse("2026-11-09T02:00:00Z")
        val revisedToday = forecast + 60_000L
        val tomorrow = forecast + 86_400_000L
        assertFalse(shouldScheduleUpcomingRelease(revisedToday, forecast, today, zone))
        assertTrue(shouldScheduleUpcomingRelease(tomorrow, forecast, today, zone))
    }

    @Test
    fun `a late release reminds once, and the next one again`() {
        val day = 86_400_000L
        fun weekly(days: Int, lastUpdate: Long = forecast - 7 * day) =
            BookForecast(forecast + days * day, lastUpdate, interval = 7).isLateSince(forecast, zone)

        // A weekly book is still looked for up to three days after its date.
        assertTrue((1..3).all { weekly(it) })
        // It never came: the next week is a release of its own.
        assertFalse(weekly(7))
        // It came, and the next one is close.
        assertFalse(weekly(3, lastUpdate = forecast + day))
        // No reminder yet, a daily book, and an interval set by hand.
        assertFalse(BookForecast(forecast, 0, 7).isLateSince(0, zone))
        assertFalse(BookForecast(forecast + day, 0, 1).isLateSince(forecast, zone))
        assertTrue(BookForecast(forecast + day, 0, -7).isLateSince(forecast, zone))
    }
}
