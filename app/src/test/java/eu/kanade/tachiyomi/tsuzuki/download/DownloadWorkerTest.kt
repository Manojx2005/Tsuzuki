package eu.kanade.tachiyomi.tsuzuki.download

import eu.kanade.tachiyomi.data.download.model.Download
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DownloadWorkerTest {

    @Test
    fun `the worker waits until the saved queue is back`() = runTest {
        val restored = MutableStateFlow(false)
        val waiting = launch { waitForQueue(restored, MutableStateFlow(emptyList())) }

        advanceTimeBy(20.seconds)
        waiting.isCompleted shouldBe false

        restored.value = true
        runCurrent()
        waiting.isCompleted shouldBe true
    }

    @Test
    fun `chapters queued meanwhile and a queue that never comes back do not hold the worker`() = runTest {
        val queue = MutableStateFlow(emptyList<Download>())
        val queued = launch { waitForQueue(MutableStateFlow(false), queue) }
        val stuck = launch { waitForQueue(MutableStateFlow(false), MutableStateFlow(emptyList())) }

        queue.value = listOf(mockk())
        runCurrent()
        queued.isCompleted shouldBe true
        stuck.isCompleted shouldBe false

        advanceTimeBy(3.minutes)
        stuck.isCompleted shouldBe true
    }

    @Test
    fun `downloads go on each time the network is back`() = runTest {
        var resumed = 0

        // Online, the switch from Wi-Fi to mobile data, online again with a changed signal, lost for good
        flowOf(true, false, false, true, true, false).resumeWhenAllowed { resumed++ }

        resumed shouldBe 2
    }
}
