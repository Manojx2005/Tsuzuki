package eu.kanade.tachiyomi.tsuzuki.track

import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.EnhancedTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.track.interactor.GetTracks
import tachiyomi.domain.track.model.Track

class OfferTrackingTest {
    @Test
    fun `asks only while signed in, switched on and not linked yet`() {
        offersTracking(enabled = true, signedIn = setOf(1, 2), linked = emptySet()) shouldBe true
        offersTracking(enabled = false, signedIn = setOf(1, 2), linked = emptySet()) shouldBe false
        offersTracking(enabled = true, signedIn = emptySet(), linked = emptySet()) shouldBe false
        offersTracking(enabled = true, signedIn = setOf(1, 2), linked = setOf(2)) shouldBe false
    }

    @Test
    fun `a link to a service the user left does not count`() {
        offersTracking(enabled = true, signedIn = setOf(1), linked = setOf(9)) shouldBe true
    }

    @Test
    fun `books ask for the services of their own kind and not for ones that link themselves`() = runTest {
        val aniList = mockk<BaseTracker> { every { id } returns 2 }
        val novelUpdates = mockk<BaseTracker> { every { id } returns 30 }
        val komga = mockk<BaseTracker>(moreInterfaces = arrayOf(EnhancedTracker::class)) { every { id } returns 6 }
        val preferences = TrackPreferences(InMemoryPreferenceStore())
        val trackers = mockk<TrackerManager>()
        val tracks = mockk<GetTracks>()
        suspend fun offers(isNovel: Boolean) = offersBookTracking(5, isNovel, preferences, trackers, tracks)

        every { trackers.loggedInMangaTrackers() } returns listOf(komga)
        every { trackers.loggedInNovelTrackers() } returns listOf(komga, novelUpdates)
        coEvery { tracks.await(5) } returns emptyList()
        offers(isNovel = false) shouldBe false
        offers(isNovel = true) shouldBe true

        // Komga linked the book by itself; AniList can still be offered.
        every { trackers.loggedInMangaTrackers() } returns listOf(komga, aniList)
        coEvery { tracks.await(5) } returns listOf(mockk<Track> { every { trackerId } returns 6 })
        offers(isNovel = false) shouldBe true
        preferences.trackOnAddingToLibrary.set(false)
        offers(isNovel = false) shouldBe false
    }
}
