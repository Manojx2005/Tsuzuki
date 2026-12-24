package eu.kanade.tachiyomi.tsuzuki.anime.ui

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.episode.model.Episode

class AnimeMissingEpisodesTest {

    private fun missing(vararg numbers: Double) = animeEpisodeGaps(numbers.toList()).sumOf { it.count }

    private fun episode(id: Long, number: Double) =
        Episode(id = id, animeId = 1, url = "/$id", name = "$id", episodeNumber = number)

    /** Episode ids, with a gap shown as minus its size. */
    private fun rows(episodes: List<Episode>) =
        animeEpisodeRows(episodes, animeEpisodeGaps(episodes.map(Episode::episodeNumber))).map {
            when (it) {
                is AnimeEpisodeRow.Item -> it.episode.id
                is AnimeEpisodeRow.Missing -> -it.gap.count.toLong()
            }
        }

    @Test
    fun `counts the whole numbers between episodes`() {
        missing(1.0, 2.0, 5.0, 7.0) shouldBe 3
        missing(1.0, 2.0, 3.0) shouldBe 0
        missing() shouldBe 0
        missing(4.0) shouldBe 0
    }

    @Test
    fun `releases by several groups and half episodes are not gaps`() {
        missing(1.0, 1.0, 2.0, 2.0, 3.0) shouldBe 0
        missing(1.0, 2.5, 3.0) shouldBe 0
        missing(1.0, 1.5, 3.0) shouldBe 1
    }

    @Test
    fun `a season that continues the numbering has nothing missing before it`() {
        missing(13.0, 14.0, 16.0) shouldBe 1
    }

    @Test
    fun `unknown numbers never make a gap`() {
        missing(-1.0, 1.0, 2.0) shouldBe 0
        missing(-1.0, -1.0, -1.0, 1.0, 4.0) shouldBe 0
        missing(Double.NaN, 1.0, 3.0) shouldBe 1
    }

    @Test
    fun `a year read as an episode number is ignored`() {
        missing(1.0, 2.0, 3.0, 2024.0) shouldBe 0
    }

    @Test
    fun `markers sit between the same neighbours in both orders`() {
        val up = listOf(episode(1, 1.0), episode(2, 1.0), episode(3, 4.0), episode(4, -1.0))
        rows(up) shouldBe listOf(1L, 2L, -2L, 3L, 4L)
        rows(up.reversed()) shouldBe listOf(4L, 3L, -2L, 2L, 1L)
    }
}
