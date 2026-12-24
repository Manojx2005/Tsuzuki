package eu.kanade.tachiyomi.tsuzuki.anime.ui

import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeDisplay
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeSort
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime

class AnimeEpisodeDefaultsTest {

    private val default = AnimeEpisodeDisplay(
        sort = AnimeEpisodeSort.UPLOAD_DATE,
        ascending = true,
        unseen = TriState.ENABLED_IS,
        showNumberOnly = true,
    )

    @Test
    fun `the stored default survives the flags round trip`() {
        AnimeEpisodeDisplay.fromFlags(default.toFlags(0L)) shouldBe default
        AnimeEpisodeDisplay.fromFlags(0L) shouldBe AnimeEpisodeDisplay()
    }

    @Test
    fun `only shows with another display are rewritten`() {
        val anime = Anime(source = 1, url = "/show", title = "Show")
        anime.needsEpisodeDisplay(default) shouldBe true
        anime.copy(episodeFlags = default.toFlags(0L)).needsEpisodeDisplay(default) shouldBe false
        // Other bits in the flags belong to Aniyomi and do not matter here.
        anime.copy(episodeFlags = 3L).needsEpisodeDisplay(AnimeEpisodeDisplay()) shouldBe false
    }
}
