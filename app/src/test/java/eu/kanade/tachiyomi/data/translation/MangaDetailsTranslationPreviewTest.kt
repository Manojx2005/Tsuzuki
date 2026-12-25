package eu.kanade.tachiyomi.data.translation

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.translation.model.TranslationEngine
import tachiyomi.domain.translation.model.TranslationResult
import tachiyomi.domain.translation.service.TranslationPreferences

class MangaDetailsTranslationPreviewTest {
    private val engine = mockk<TranslationEngine>()
    private val manager = mockk<TranslationEngineManager> {
        every { getSelectedEngine() } returns engine
    }
    private val preferences = mockk<TranslationPreferences> {
        every { sourceLanguage() } returns mockk { every { get() } returns "ja" }
        every { targetLanguage() } returns mockk { every { get() } returns "en" }
    }
    private val book = Manga.create().copy(title = "Title", description = "Summary", genre = listOf("Tag"))

    @Test
    fun `the preview keeps all three sections for rendering by a recreated dialog`() = runTest {
        coEvery { engine.translateSingle("Title", "ja", "en") } returns TranslationResult.Success(listOf("Book"))
        coEvery { engine.translateSingle("Summary", "ja", "en") } returns TranslationResult.Success(listOf("About"))
        coEvery { engine.translate(listOf("Tag"), "ja", "en") } returns TranslationResult.Success(listOf("Topic"))

        val preview = loadMangaDetailsTranslation(book, manager, preferences, "Failed")
        assertEquals(MangaDetailsTranslationPreview("Book", "About", listOf("Topic")), preview)
        coVerify(exactly = 2) { engine.translateSingle(any(), "ja", "en") }
        coVerify(exactly = 1) { engine.translate(any(), "ja", "en") }
    }

    @Test
    fun `closing the request cancels translation without attempting more sections`() = runTest {
        coEvery { engine.translateSingle("Title", "ja", "en") } throws CancellationException()

        val result = runCatching { loadMangaDetailsTranslation(book, manager, preferences, "Failed") }
        assertTrue(result.exceptionOrNull() is CancellationException)
        coVerify(exactly = 1) { engine.translateSingle(any(), "ja", "en") }
        coVerify(exactly = 0) { engine.translate(any(), any(), any()) }
    }
}
