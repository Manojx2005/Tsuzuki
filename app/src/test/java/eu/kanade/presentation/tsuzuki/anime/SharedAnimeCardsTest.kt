package eu.kanade.presentation.tsuzuki.anime

import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeDisplay
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeSort
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadQueue
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import eu.kanade.tachiyomi.tsuzuki.anime.ui.sortedBy
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SharedAnimeCardsTest {
    @Test
    fun episodesShowTheDownloadStatesOfChapters() {
        val shown = (listOf(null) + AnimeDownloadStatus.entries).associateWith { it.asChapterState() }
        assertEquals(Download.State.NOT_DOWNLOADED, shown[null])
        assertEquals(Download.State.QUEUE, shown[AnimeDownloadStatus.Queued])
        assertEquals(Download.State.QUEUE, shown[AnimeDownloadStatus.Removing])
        assertEquals(Download.State.DOWNLOADED, shown[AnimeDownloadStatus.Saved])
        assertEquals(Download.State.ERROR, shown[AnimeDownloadStatus.Failed])
    }

    @Test
    fun startingAnEpisodeAddsItOnceAndRetriesAFailedOne() = runTest {
        val downloads = mockk<AnimeDownloads>(relaxed = true)
        var added = 0
        downloads.runAction(ChapterDownloadAction.START, 1, null) { added++ }
        downloads.runAction(ChapterDownloadAction.START, 1, AnimeDownloadStatus.Queued) { added++ }
        downloads.runAction(ChapterDownloadAction.START, 1, AnimeDownloadStatus.Failed) { added++ }
        assertEquals(1, added)
        coVerify(exactly = 1) { downloads.retryAndAwait(1) }
        verify(exactly = 0) { downloads.move(any(), any()) }
        verify(exactly = 0) { downloads.remove(any()) }
    }

    @Test
    fun startNowMovesToTheTopAndCancelRemoves() = runTest {
        val downloads = mockk<AnimeDownloads>(relaxed = true)
        every { downloads.state } returns MutableStateFlow(AnimeDownloadQueue(paused = true))
        downloads.runAction(ChapterDownloadAction.START_NOW, 7, AnimeDownloadStatus.Queued) { error("already queued") }
        verify { downloads.move(7, true) }
        verify { downloads.setPaused(false) }
        downloads.runAction(ChapterDownloadAction.CANCEL, 7, AnimeDownloadStatus.Queued) { error("not added") }
        verify(exactly = 1) { downloads.remove(7) }
    }

    @Test
    fun newestAndOldestKeepTheSortUnlessItWasTheUploadDate() {
        val byNumber = AnimeEpisodeDisplay(sort = AnimeEpisodeSort.NUMBER, ascending = true)
        assertEquals(byNumber.copy(ascending = false), byNumber.sortedBy(byUploadDate = false, newest = true))
        val byDate = byNumber.sortedBy(byUploadDate = true, newest = true)
        assertEquals(AnimeEpisodeSort.UPLOAD_DATE, byDate.sort)
        val back = byDate.sortedBy(byUploadDate = false, newest = false)
        assertEquals(AnimeEpisodeSort.SOURCE, back.sort)
        assertEquals(true, back.ascending)
    }

    @Test
    fun aQueueThatCannotBeSavedDoesNotCloseTheApp() = runTest {
        val downloads = mockk<AnimeDownloads>(relaxed = true)
        downloads.runAction(ChapterDownloadAction.START, 1, null) { error("disk full") }
        verify(exactly = 0) { downloads.move(any(), any()) }
    }
}
