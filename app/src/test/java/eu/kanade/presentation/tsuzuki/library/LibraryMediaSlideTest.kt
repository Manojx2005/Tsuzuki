package eu.kanade.presentation.tsuzuki.library

import eu.kanade.presentation.tsuzuki.anime.AnimeLibraryTab
import eu.kanade.presentation.tsuzuki.library.LibraryMedia.ALL
import eu.kanade.presentation.tsuzuki.library.LibraryMedia.ANIME
import eu.kanade.presentation.tsuzuki.library.LibraryMedia.MANGA
import eu.kanade.presentation.tsuzuki.library.LibraryMedia.NOVELS
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.NovelsTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState

class LibraryMediaSlideTest {
    @Test
    fun `segments in each library mode`() {
        libraryMedia(joined = true, hideManga = false, anime = true) shouldBe listOf(ALL, NOVELS, MANGA, ANIME)
        libraryMedia(joined = true, hideManga = true, anime = true) shouldBe listOf(ALL, ANIME)
        libraryMedia(joined = false, hideManga = false, anime = true) shouldBe listOf(NOVELS, MANGA, ANIME)
        libraryMedia(joined = false, hideManga = true, anime = true) shouldBe listOf(NOVELS, ANIME)
        libraryMedia(joined = true, hideManga = false, anime = false) shouldBe listOf(ALL, NOVELS, MANGA)
    }

    @Test
    fun `the row that fades out highlights the same segment as the one that appears`() {
        for (joined in listOf(true, false)) {
            for (hideManga in listOf(true, false)) {
                for (filter in TriState.entries) {
                    for (current in listOf(NovelsTab, AnimeLibraryTab)) {
                        val rows = listOf(NovelsTab, AnimeLibraryTab).map {
                            selectedLibraryMedia(current, it, joined, hideManga, filter)
                        }
                        rows[0] shouldBe rows[1]
                        (rows[0] in libraryMedia(joined, hideManga, anime = true)) shouldBe true
                    }
                }
            }
        }
        selectedLibraryMedia(LibraryTab, NovelsTab, false, false, TriState.DISABLED) shouldBe MANGA
        selectedLibraryMedia(NovelsTab, AnimeLibraryTab, true, false, TriState.ENABLED_NOT) shouldBe MANGA
        // Leaving the library altogether moves nothing.
        selectedLibraryMedia(MoreTab, AnimeLibraryTab, true, false, TriState.DISABLED) shouldBe ANIME
    }

    @Test
    fun `filter and segment belong together`() {
        for (filter in TriState.entries) novelFilterOf(libraryMediaOf(filter)) shouldBe filter
    }

    @Test
    fun `the starting segment is used once and forgotten after a tap back`() {
        LibraryMediaSlide.leave(2)
        LibraryMediaSlide.take() shouldBe 2f
        LibraryMediaSlide.take() shouldBe null
        LibraryMediaSlide.leave(1)
        LibraryMediaSlide.clear()
        LibraryMediaSlide.take() shouldBe null
    }
}
