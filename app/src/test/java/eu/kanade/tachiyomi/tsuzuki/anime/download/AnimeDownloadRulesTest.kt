package eu.kanade.tachiyomi.tsuzuki.anime.download

import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeHosterEntry
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeHosterState
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.episode.model.Episode
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

class AnimeDownloadRulesTest {

    private fun episode(id: Long, number: Double, seen: Boolean = false, bookmark: Boolean = false) =
        Episode(1, "/$id", "$id", id = id, episodeNumber = number, seen = seen, bookmark = bookmark)

    private fun saved(
        option: AnimeSaveOption,
        episodes: List<Episode>,
        statuses: Map<Long, AnimeDownloadStatus> = emptyMap(),
    ) = animeEpisodesToSave(option, episodes, statuses).map { it.id }

    @Test
    fun `next takes unwatched episodes in order, one release of each`() {
        val episodes = listOf(
            episode(1, 1.0, seen = true),
            episode(2, 1.0),
            episode(3, 2.0),
            episode(4, 2.0),
            episode(5, 3.0),
            episode(6, 4.0),
        )
        saved(AnimeSaveOption.NEXT_1, episodes) shouldBe listOf(3L)
        saved(AnimeSaveOption.NEXT_5, episodes) shouldBe listOf(3L, 5L, 6L)
        saved(AnimeSaveOption.UNWATCHED, episodes) shouldBe listOf(3L, 5L, 6L)
    }

    @Test
    fun `next skips what is saved or waiting and tries failed episodes again`() {
        val episodes = (1L..5L).map { episode(it, it.toDouble()) }
        val statuses = mapOf(
            1L to AnimeDownloadStatus.Saved,
            2L to AnimeDownloadStatus.Queued,
            3L to AnimeDownloadStatus.Failed,
            4L to AnimeDownloadStatus.Removing,
        )
        saved(AnimeSaveOption.NEXT_5, episodes, statuses) shouldBe listOf(3L, 5L)
    }

    @Test
    fun `episodes without a number are all kept, and bookmarks ignore watched`() {
        val episodes = listOf(episode(1, -1.0), episode(2, -1.0), episode(3, 1.0, seen = true, bookmark = true))
        saved(AnimeSaveOption.UNWATCHED, episodes) shouldBe listOf(1L, 2L)
        saved(AnimeSaveOption.BOOKMARKED, episodes) shouldBe listOf(3L)
        saved(AnimeSaveOption.ALL, episodes) shouldBe listOf(1L, 2L, 3L)
    }

    @Test
    fun `a failure waits longer each time and then gives up`() {
        val error = IOException("reset")
        (1..4).map { animeDownloadRetryDelay(it, error) } shouldBe listOf(2.seconds, 4.seconds, 8.seconds, null)
        animeDownloadRetryDelay(1, UnsupportedAnimeDownload()) shouldBe null
        animeDownloadRetryDelay(1, AnimeDownloadLowSpace()) shouldBe null
    }

    @Test
    fun `an unknown amount of free space does not stop a download`() {
        animeSpaceIsLow(-1) shouldBe false
        animeSpaceIsLow(0) shouldBe true
        animeSpaceIsLow(ANIME_MIN_FREE_BYTES) shouldBe false
    }

    @Test
    fun `the chosen video goes first, then its server, then the usual order`() {
        val a = listOf(Video(videoTitle = "1080p"), Video(videoTitle = "720p"))
        val b = listOf(Video(videoTitle = "1080p"), Video(videoTitle = "720p"))
        val hosters = listOf("A" to a, "B" to b).map { (name, videos) ->
            AnimeHosterEntry(Hoster(hosterName = name, memo = JsonObject(emptyMap())), AnimeHosterState.Ready(videos))
        }
        fun order(choice: AnimeVideoChoice?) = animeVideosWithChoice(a + b, hosters, choice).map { video ->
            (a + b).indexOfFirst { it === video }
        }
        order(null) shouldBe listOf(0, 1, 2, 3)
        order(AnimeVideoChoice("B", "720p")) shouldBe listOf(3, 2, 0, 1)
        order(AnimeVideoChoice("gone", "720p")) shouldBe listOf(0, 1, 2, 3)
    }

    @Test
    fun `a queue saved before the new fields still loads, and a new pick replaces an old one`() {
        val old = """{"entries":[{"sourceId":1,"animeId":2,"episodeId":3,"sourceName":"S","animeTitle":"A",""" +
            """"episodeTitle":"E","status":"Failed"}]}"""
        val queue = Json.decodeFromString<AnimeDownloadQueue>(old)
        val failed = queue.entries.single()
        failed.choice shouldBe null
        failed.lowSpace shouldBe false
        val choice = AnimeVideoChoice("A", "720p")
        val again = queue.enqueue(failed.copy(status = AnimeDownloadStatus.Queued, choice = choice)).entries.single()
        again.status shouldBe AnimeDownloadStatus.Queued
        again.choice shouldBe choice
    }
}
