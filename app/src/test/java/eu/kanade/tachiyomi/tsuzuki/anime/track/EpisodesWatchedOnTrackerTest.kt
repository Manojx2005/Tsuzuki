package eu.kanade.tachiyomi.tsuzuki.anime.track

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.track.anime.model.AnimeTrack

class EpisodesWatchedOnTrackerTest {
    private fun episode(number: Double, seen: Boolean = false, url: String = "e$number") =
        Episode(1, url, url, episodeNumber = number, seen = seen)

    private fun watched(progress: Double, total: Long, vararg episodes: Episode) = episodesWatchedOnTracker(
        AnimeTrack(
            animeId = 1,
            syncId = 2,
            remoteId = 3,
            title = "Show",
            remoteUrl = "",
            lastEpisodeSeen = progress,
            totalEpisodes = total,
        ),
        episodes.toList(),
    ).map { it.url }

    @Test
    fun `takes every unwatched episode up to the progress, from every group`() {
        watched(
            2.0,
            12,
            episode(1.0, seen = true),
            episode(1.5),
            episode(2.0, url = "sub"),
            episode(2.0, url = "dub"),
            episode(3.0),
        ) shouldBe listOf("e1.5", "sub", "dub")
    }

    @Test
    fun `leaves episodes without a number alone`() {
        watched(5.0, 12, episode(-1.0), episode(Double.NaN), episode(1.0)) shouldBe listOf("e1.0")
    }

    @Test
    fun `nothing watched on the service marks nothing`() {
        watched(0.0, 12, episode(0.0), episode(1.0)) shouldBe emptyList()
    }

    @Test
    fun `a list over several seasons is left alone`() {
        // The entry is season 2; its episode 3 is the list's 15.
        watched(3.0, 12, episode(1.0), episode(3.0), episode(15.0)) shouldBe emptyList()
        // Half episodes after the last one are not another season, and an unknown total says nothing.
        watched(1.0, 12, episode(1.0), episode(12.5)) shouldBe listOf("e1.0")
        watched(1.0, 0, episode(1.0), episode(15.0)) shouldBe listOf("e1.0")
    }
}
