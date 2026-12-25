package eu.kanade.tachiyomi.tsuzuki.massimport

import eu.kanade.tachiyomi.source.online.HttpSource
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.service.SourceManager

class ImportSourcesTest {

    @Test
    fun `an import started in a new process waits until the sources are loaded`() = runTest {
        val loaded = MutableStateFlow(false)
        val source = mockk<HttpSource>()
        val manager = mockk<SourceManager>()
        every { manager.isInitialized } returns loaded
        every { manager.getAll() } answers { if (loaded.value) listOf(source) else emptyList() }

        val sources = async { loadedImportSources(manager) }
        advanceTimeBy(3_000)
        sources.isCompleted shouldBe false

        loaded.value = true
        sources.await() shouldBe listOf(source)
    }
}
