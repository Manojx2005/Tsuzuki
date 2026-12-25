package eu.kanade.tachiyomi.data.translation

import android.content.Context
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.translation.service.TranslationPreferences
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/** The background job waits until the service is no longer running, so it must be running once it was started. */
class TranslationServiceStartTest {

    @Test
    fun `a started queue counts as running before its first chapter is under way`() {
        val beforeFirstChapter = CountDownLatch(1)
        val languageReads = AtomicInteger()
        val context = mockk<Context>()
        every { context.filesDir } returns File("folder-that-does-not-exist")
        val preferences = mockk<TranslationPreferences>()
        every { preferences.translationEnabled().get() } returns true
        every { preferences.targetLanguage().get() } returns "en"
        every { preferences.sourceLanguage().get() } answers {
            // The first read belongs to adding the chapter, the next one to taking it off the queue.
            if (languageReads.incrementAndGet() > 1) beforeFirstChapter.await()
            "ja"
        }
        val service = TranslationService(
            context = context,
            sourceManager = mockk(),
            translationPreferences = preferences,
            translationEngineManager = mockk(),
            downloadProvider = mockk(),
            downloadCache = mockk(),
            translatedChapterRepository = mockk(),
            getManga = mockk(),
            getChapter = mockk(),
            updateChapter = mockk(),
        )

        try {
            service.enqueue(Manga.create().copy(id = 1), Chapter.create().copy(id = 1))

            service.progressState.value.isRunning shouldBe true
        } finally {
            service.stop()
            beforeFirstChapter.countDown()
        }
        service.progressState.value.isRunning shouldBe false
    }
}
