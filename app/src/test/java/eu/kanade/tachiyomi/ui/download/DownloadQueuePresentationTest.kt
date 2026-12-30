package eu.kanade.tachiyomi.ui.download

import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadEntry
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadQueue
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.i18n.MR

class DownloadQueuePresentationTest {
    @Test
    fun `the anime tab is available only with anime enabled`() {
        selectedDownloadQueueTab(requested = 3, animeEnabled = true) shouldBe 3
        selectedDownloadQueueTab(requested = 3, animeEnabled = false) shouldBe 2
        selectedDownloadQueueTab(requested = -1, animeEnabled = true) shouldBe 0
    }

    @Test
    fun `empty novels and manga show no downloads and no queue control`() {
        for (tab in listOf(0, 1)) {
            emptyMessage(tab) shouldBe MR.strings.information_no_downloads
            showDownloadQueueControl(tab, hasManga = false, hasNovels = false, animeHasQueued = false) shouldBe false
        }
    }

    @Test
    fun `a populated tab hides the empty message while the other tab can still be empty`() {
        emptyMessage(tab = 0, hasNovels = true) shouldBe null
        emptyMessage(tab = 1, hasNovels = true) shouldBe MR.strings.information_no_downloads
        emptyMessage(tab = 1, hasManga = true) shouldBe null
        emptyMessage(tab = 0, hasManga = true) shouldBe MR.strings.information_no_downloads
    }

    @Test
    fun `translations show idle only with neither work queued nor work running`() {
        emptyMessage(tab = 2) shouldBe MR.strings.pref_translation_status_idle
        emptyMessage(tab = 2, hasTranslations = true) shouldBe null
        emptyMessage(tab = 2, translating = true) shouldBe null
    }

    @Test
    fun `books and anime reflect their own running or paused worker`() {
        downloadQueueRunning(animeSelected = false, animePaused = true, sharedRunning = true) shouldBe true
        downloadQueueRunning(animeSelected = false, animePaused = false, sharedRunning = false) shouldBe false
        downloadQueueRunning(animeSelected = true, animePaused = false, sharedRunning = false) shouldBe true
        downloadQueueRunning(animeSelected = true, animePaused = true, sharedRunning = true) shouldBe false
    }

    @Test
    fun `the empty message follows the filter but the control follows the whole queue`() {
        emptyMessage(tab = 0, errorsOnly = true) shouldBe MR.strings.tsz_downloads_no_errors
        emptyMessage(tab = 1, errorsOnly = true) shouldBe MR.strings.tsz_downloads_no_errors
        emptyMessage(tab = 0, hasNovels = true, errorsOnly = true) shouldBe null
        emptyMessage(tab = 2, errorsOnly = true) shouldBe MR.strings.pref_translation_status_idle
        showDownloadQueueControl(selectedTab = 0, hasManga = false, hasNovels = true, animeHasQueued = false) shouldBe
            true
    }

    @Test
    fun `only failed anime rows offer retry and clear without a queue control`() {
        val queue = AnimeDownloadQueue(entries = listOf(episode(AnimeDownloadStatus.Failed)))
        queue.hasFailedEpisodes shouldBe true
        queue.hasQueuedEpisodes shouldBe false
        showAnimeControl(queue) shouldBe false
    }

    @Test
    fun `queued anime keep their control while paused and saved anime do not offer retry`() {
        val queued = AnimeDownloadQueue(entries = listOf(episode(AnimeDownloadStatus.Queued)), paused = true)
        showAnimeControl(queued) shouldBe true
        queued.hasFailedEpisodes shouldBe false
        val saved = AnimeDownloadQueue(entries = listOf(episode(AnimeDownloadStatus.Saved)))
        saved.hasQueuedEpisodes shouldBe false
        saved.hasFailedEpisodes shouldBe false
        val empty = AnimeDownloadQueue()
        empty.hasQueuedEpisodes shouldBe false
        empty.hasFailedEpisodes shouldBe false
    }

    @Test
    fun `the filter means the same for chapters and episodes`() {
        val chapters = listOf(Download.State.DOWNLOADING, Download.State.QUEUE, Download.State.ERROR)
        chapters.map { DownloadQueueFilter.Active.matches(it) } shouldBe listOf(true, true, false)
        chapters.map { DownloadQueueFilter.Errors.matches(it) } shouldBe listOf(false, false, true)
        val episodes = listOf(AnimeDownloadStatus.Queued, AnimeDownloadStatus.Saved, AnimeDownloadStatus.Failed)
        episodes.map { DownloadQueueFilter.Active.matches(it) } shouldBe listOf(true, false, false)
        episodes.map { DownloadQueueFilter.Errors.matches(it) } shouldBe listOf(false, false, true)
        episodes.all { DownloadQueueFilter.All.matches(it) } shouldBe true
    }

    @Test
    fun `an anime tab without matching episodes says so`() {
        downloadQueueEmptyMessage(3, { true }, { true }, { true }, { false }, errorsOnly = true) { false } shouldBe
            MR.strings.tsz_downloads_no_errors
    }

    private fun showAnimeControl(queue: AnimeDownloadQueue): Boolean =
        showDownloadQueueControl(3, hasManga = false, hasNovels = false, animeHasQueued = queue.hasQueuedEpisodes)

    private fun emptyMessage(
        tab: Int,
        hasManga: Boolean = false,
        hasNovels: Boolean = false,
        hasTranslations: Boolean = false,
        translating: Boolean = false,
        errorsOnly: Boolean = false,
    ) = downloadQueueEmptyMessage(tab, { hasManga }, { hasNovels }, { hasTranslations }, { translating }, errorsOnly)

    private fun episode(status: AnimeDownloadStatus) = AnimeDownloadEntry(
        sourceId = 1,
        animeId = 2,
        episodeId = 3,
        sourceName = "Source",
        animeTitle = "Show",
        episodeTitle = "Episode",
        status = status,
    )
}
