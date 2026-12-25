package eu.kanade.tachiyomi.tsuzuki.anime.ui

import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.error.ErrorReason
import eu.kanade.tachiyomi.tsuzuki.error.MissingSourceException
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.net.UnknownHostException

class AnimeDetailsErrorTest {
    @Test
    fun `details retain the reason from each failed refresh instead of a generic flag`() = runTest {
        val source = mockk<AnimeSource>()
        every { source.id } returns 1L
        val library = mockk<AnimeLibraryStore>()
        val initial = SAnime.create().apply { url = "/fixture" }
        val model = AnimeDetailsScreenModel(
            RegisteredAnimeSource(source, "fixture", "Fixture", 16.0),
            initial,
            library,
            this,
            defaults = mockk(),
        )
        val failures = listOf(
            UnknownHostException("fixture.invalid") to ErrorReason.NETWORK,
            HttpException(503) to ErrorReason.SERVER,
            HttpException(403) to ErrorReason.CHALLENGE,
            MissingSourceException() to ErrorReason.EXTENSION,
        )

        for ((failure, reason) in failures) {
            coEvery { library.getAnime(1L, "/fixture") } throws failure
            model.refresh()
            val failed = model.state.first { !it.refreshing && it.refreshError?.reason == reason }
            assertEquals(reason, failed.refreshError?.reason)
        }
    }
}
