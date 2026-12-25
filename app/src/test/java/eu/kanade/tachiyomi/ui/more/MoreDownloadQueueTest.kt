package eu.kanade.tachiyomi.ui.more

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MoreDownloadQueueTest {
    @Test
    fun `the empty queue has no status even if the downloader is still stopping`() {
        moreDownloadQueueState(pending = 0, running = false) shouldBe DownloadQueueState.Stopped
        moreDownloadQueueState(pending = 0, running = true) shouldBe DownloadQueueState.Stopped
    }

    @Test
    fun `running downloads show the pending count`() {
        moreDownloadQueueState(pending = 1, running = true) shouldBe DownloadQueueState.Downloading(1)
        moreDownloadQueueState(pending = 4, running = true) shouldBe DownloadQueueState.Downloading(4)
    }

    @Test
    fun `a stopped worker with remaining entries shows paused and keeps the count`() {
        moreDownloadQueueState(pending = 4, running = false) shouldBe DownloadQueueState.Paused(4)
    }
}
