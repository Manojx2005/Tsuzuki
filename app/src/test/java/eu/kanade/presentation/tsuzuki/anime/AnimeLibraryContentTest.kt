package eu.kanade.presentation.tsuzuki.anime

import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryEntry
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibrarySort
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeUpdateEpisode
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.anime.model.AnimeCategory

@OptIn(ExperimentalCoroutinesApi::class)
class AnimeLibraryContentTest {
    @Test
    fun `nothing is shown before the shelves are known, and airing times are read only for that order`() = runTest {
        val shelves = MutableSharedFlow<List<AnimeCategory>>(replay = 1)
        val sort = MutableStateFlow(AnimeLibrarySort.TITLE)
        val episode = AnimeUpdateEpisode(1L, "Show", 2L, "Episode", null, 3L)
        var airingReads = 0
        val shown = mutableListOf<AnimeLibraryContent>()
        backgroundScope.launch {
            animeLibraryContentFlow(
                entries = flowOf(emptyList<AnimeLibraryEntry>()),
                shelves = shelves,
                tracks = flowOf(emptyList()),
                aniList = flowOf(emptyMap()),
                sort = sort,
                airingFrom = {
                    airingReads++
                    flowOf(listOf(episode))
                },
                sourceNames = flowOf(mapOf(1L to "Source")),
            ).collect(shown::add)
        }
        runCurrent()
        shown shouldBe emptyList()

        shelves.emit(emptyList())
        runCurrent()
        shown.single().dated shouldBe emptyList()
        shown.single().sourceNames shouldBe mapOf(1L to "Source")
        airingReads shouldBe 0

        sort.value = AnimeLibrarySort.NEXT_AIRING
        runCurrent()
        shown.last().dated shouldBe listOf(episode)
        airingReads shouldBe 1
    }
}
