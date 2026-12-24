package eu.kanade.tachiyomi.tsuzuki.upcoming

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeNextAiring
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.entries.anime.model.Anime
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class UpcomingAnimeTest {
    private val zone = TimeZone.of("Asia/Tokyo")
    private val now = Instant.parse("2026-12-24T03:00:00Z")
    private val show = Anime(source = 1, url = "/show", title = "Show", id = 7, status = SAnime.ONGOING.toLong())

    private fun weekly(last: Instant, count: Int = 5) = List(count) { (last - (7 * it).days).toEpochMilliseconds() }

    @Test
    fun `AniList's time wins and the episodes are not even read`() = runTest {
        val airing = AnimeNextAiring(9, (now + 5.hours).toEpochMilliseconds())
        upcomingAnime(show, airing, now, zone) { error("not needed") } shouldBe
            UpcomingAnime(show, airing.airingAt, episode = 9)
    }

    @Test
    fun `a passed AniList time gives way to the source's own future date`() = runTest {
        val aired = AnimeNextAiring(9, (now - 1.hours).toEpochMilliseconds())
        val dated = (now + 3.days).toEpochMilliseconds()
        upcomingAnime(show, aired, now, zone) { weekly(now - 4.days) + dated } shouldBe UpcomingAnime(show, dated)
    }

    @Test
    fun `only running shows get an estimate`() = runTest {
        val last = now - 2.days
        upcomingAnime(show, null, now, zone) { weekly(last) } shouldBe
            UpcomingAnime(show, (last + 7.days).toEpochMilliseconds(), estimated = true)
        upcomingAnime(show.copy(status = SAnime.COMPLETED.toLong()), null, now, zone) { weekly(last) } shouldBe null
    }

    @Test
    fun `an estimate needs a pattern`() {
        predictedRelease(emptyList(), now, zone) shouldBe null
        // A whole season uploaded on one day.
        predictedRelease(List(12) { (now - 2.days).toEpochMilliseconds() + it }, now, zone) shouldBe null
        predictedRelease(weekly(now - 2.days, count = 2), now, zone) shouldBe null
        predictedRelease(List(4) { (now - (90 * it + 1).days).toEpochMilliseconds() }, now, zone) shouldBe null
    }

    @Test
    fun `one missed week moves on, a longer break gives no date`() {
        val oneMissed = now - 9.days
        predictedRelease(weekly(oneMissed), now, zone) shouldBe (oneMissed + 14.days).toEpochMilliseconds()
        predictedRelease(weekly(now - 30.days), now, zone) shouldBe null
    }

    @Test
    fun `an extra episode in between does not change the usual gap`() {
        val last = now - 1.days
        predictedRelease(weekly(last) + (last - 2.days).toEpochMilliseconds(), now, zone) shouldBe
            (last + 7.days).toEpochMilliseconds()
    }

    @Test
    fun `shows are listed under their local day in time order`() {
        val late = UpcomingAnime(show, Instant.parse("2026-12-24T14:59:00Z").toEpochMilliseconds())
        val early = UpcomingAnime(show.copy(id = 8), Instant.parse("2026-12-24T03:30:00Z").toEpochMilliseconds())
        val nextDay = UpcomingAnime(show.copy(id = 9), Instant.parse("2026-12-24T15:00:00Z").toEpochMilliseconds())

        upcomingAnimeByDate(listOf(nextDay, late, early), zone) shouldBe mapOf(
            LocalDate(2026, 12, 24) to listOf(early, late),
            LocalDate(2026, 12, 25) to listOf(nextDay),
        )
    }

    @Test
    fun `anime reminders don't touch a book with the same id`() {
        val store = InMemoryPreferenceStore()
        upcomingAnimeReminderPreferences(store).setEnabled(7, true)
        upcomingAnimeReminderPreferences(store).lastNotified(7).set(1L)
        UpcomingReminderPreferences(store).enabled.get() shouldBe emptySet()
        UpcomingReminderPreferences(store).lastNotified(7).get() shouldBe 0L
    }
}
