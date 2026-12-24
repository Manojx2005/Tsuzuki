package eu.kanade.tachiyomi.ui.reader.loader

import eu.kanade.tachiyomi.data.cache.ChapterCache
import eu.kanade.tachiyomi.data.database.models.ChapterImpl
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Response
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class HttpPageLoaderTest {
    private val started = CopyOnWriteArrayList<Int>()
    private val stalled = ConcurrentHashMap<Int, CompletableDeferred<Unit>>()

    private val source = mockk<HttpSource> {
        every { isNovelSource } returns false
        coEvery { getImage(any(), any()) } coAnswers {
            val page = firstArg<Page>()
            started += page.index
            stalled[page.index]?.await()
            mockk<Response>()
        }
    }
    private val cache = mockk<ChapterCache>(relaxed = true) { every { isImageInCache(any()) } returns false }
    private val chapter = ReaderChapter(ChapterImpl())
    private val pages = List(20) { index -> ReaderPage(index, imageUrl = "$index").also { it.chapter = chapter } }
    private val loader = HttpPageLoader(chapter, source, cache)

    init {
        chapter.state = ReaderChapter.State.Loaded(pages)
    }

    @AfterEach
    fun stop() = loader.recycle()

    @Test
    fun `the selected page loads while a page near it is stalled`() = test {
        stall(0)
        val viewer = launch { loader.loadPage(pages[0]) }
        pages[0].awaitState(Page.State.DownloadImage)

        loader.onPageSelected(pages[1])

        pages[1].awaitState(Page.State.Ready)
        assertEquals(Page.State.DownloadImage, pages[0].status)
        viewer.cancel()
    }

    @Test
    fun `a jump drops the load left behind and does not wait for it`() = test {
        stall(0)
        val viewer = launch { loader.loadPage(pages[0]) }
        pages[0].awaitState(Page.State.DownloadImage)
        viewer.cancel()
        viewer.join()

        loader.onPageSelected(pages[10])

        pages[10].awaitState(Page.State.Ready)
        pages[0].awaitState(Page.State.Queue)
        val next = launch { loader.loadPage(pages[11]) }
        pages[11].awaitState(Page.State.Ready)
        assertEquals(1, started.count { it == 0 })
        next.cancel()
    }

    @Test
    fun `a dropped page still on screen loads later`() = test {
        stall(0)
        val viewer = launch { loader.loadPage(pages[0]) }
        pages[0].awaitState(Page.State.DownloadImage)

        stalled.remove(0)
        loader.onPageSelected(pages[10])

        pages[0].awaitState(Page.State.Ready)
        viewer.cancel()
    }

    @Test
    fun `going back to a page right after leaving it loads it`() = test {
        stall(0)
        loader.onPageSelected(pages[0])
        pages[0].awaitState(Page.State.DownloadImage)

        stalled.remove(0)
        loader.onPageSelected(pages[10])
        loader.onPageSelected(pages[0])

        pages[0].awaitState(Page.State.Ready)
    }

    @Test
    fun `retry fetches a page that loaded but could not be shown`() = test {
        val viewer = launch { loader.loadPage(pages[19]) }
        pages[19].awaitState(Page.State.Ready)

        loader.retryPage(pages[19])

        while (started.size < 2) delay(5)
        pages[19].awaitState(Page.State.Ready)
        viewer.cancel()
    }

    @Test
    fun `a source that times out shows an error instead of loading forever`() = test {
        coEvery { source.getImage(any(), any()) } coAnswers {
            started += firstArg<Page>().index
            withTimeout(10) { awaitCancellation() }
        }
        loader.onPageSelected(pages[19])
        val viewer = launch { loader.loadPage(pages[19]) }

        pages[19].statusFlow.first { it is Page.State.Error }
        delay(100)

        assertEquals(1, started.size)
        viewer.cancel()
    }

    @Test
    fun `a dropped page waits behind the pages wanted now`() = test {
        stall(0)
        stall(10)
        val viewers = launch { loader.loadPage(pages[0]) }
        pages[0].awaitState(Page.State.DownloadImage)
        val next = launch { loader.loadPage(pages[11]) }
        // Long enough for page 11 to be waiting in the queue
        delay(50)

        stalled.remove(0)
        loader.onPageSelected(pages[10])
        pages[0].awaitState(Page.State.Ready)
        pages[11].awaitState(Page.State.Ready)

        assertTrue(started.indexOf(11) < started.lastIndexOf(0))
        viewers.cancel()
        next.cancel()
    }

    @Test
    fun `closing the chapter ends the wait for a page`() = test {
        stall(19)
        val viewer = launch { loader.loadPage(pages[19]) }
        pages[19].awaitState(Page.State.DownloadImage)

        loader.recycle()

        pages[19].statusFlow.first { it is Page.State.Error }
        viewer.cancel()
        // Returns, and leaves the page alone
        loader.loadPage(pages[19])
        assertTrue(pages[19].status is Page.State.Error)
    }

    private fun stall(index: Int) {
        stalled[index] = CompletableDeferred()
    }

    private fun test(block: suspend CoroutineScope.() -> Unit) =
        runBlocking { withTimeout(5_000) { block() } }

    private suspend fun ReaderPage.awaitState(state: Page.State) = statusFlow.first { it == state }
}
