package eu.kanade.tachiyomi.tsuzuki.track

import eu.kanade.tachiyomi.data.track.anilist.dto.ALOAuth
import eu.kanade.tachiyomi.data.track.anilist.dto.isExpired
import io.kotest.matchers.shouldBe
import kotlinx.datetime.TimeZone
import org.junit.jupiter.api.Test
import java.time.Instant

class TrackerDatesTest {

    @Test
    fun `a day of a tracker stays the same day west of Greenwich`() {
        val zone = TimeZone.of("America/New_York")

        trackerDay("2026-03-05T00:00:00.000Z", zone) shouldBe time("2026-03-05T05:00:00Z")
        trackerDay("2026-03-05", zone) shouldBe time("2026-03-05T05:00:00Z")
        trackerDay(null, zone) shouldBe 0
        trackerDay("soon", zone) shouldBe 0
    }

    @Test
    fun `the day of the start can also be the finish, and the future can't be chosen`() {
        // Read at 23:30 on the 5th in Tokyo, which is still the 5th there
        val finish = TrackSelectableDates(
            start = false,
            startDate = time("2026-03-05T14:30:00Z"),
            finishDate = 0,
            now = time("2026-03-06T16:00:00Z"),
            zone = TimeZone.of("Asia/Tokyo"),
        )

        finish.isSelectableDate(time("2026-03-04T00:00:00Z")) shouldBe false
        finish.isSelectableDate(time("2026-03-05T00:00:00Z")) shouldBe true
        // Already the 7th in Tokyo
        finish.isSelectableDate(time("2026-03-07T00:00:00Z")) shouldBe true
        finish.isSelectableDate(time("2026-03-08T00:00:00Z")) shouldBe false
        finish.isSelectableYear(2025) shouldBe false
        finish.isSelectableYear(2027) shouldBe false
    }

    @Test
    fun `an AniList login runs out after its year, not a thousand years later`() {
        val now = time("2026-03-05T00:00:00Z")
        fun login(expires: Long) = ALOAuth("token", "Bearer", expires, 1)

        login(now + 120_000).isExpired(now) shouldBe false
        login(now - 1).isExpired(now) shouldBe true
        login(now / 1000 + 120).isExpired(now) shouldBe false
        login(now / 1000 - 1).isExpired(now) shouldBe true
    }

    private fun time(text: String) = Instant.parse(text).toEpochMilli()
}
