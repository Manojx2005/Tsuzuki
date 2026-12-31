package eu.kanade.presentation.tsuzuki.components

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WarmFlowsTest {
    @Test
    fun `the last value is there at once and nothing is read while nobody looks`() = runTest {
        val source = MutableStateFlow(listOf(1))
        var reads = 0
        val warm = WarmFlows(backgroundScope)
        val flow = warm.get("a") { source.onStart { reads++ } }

        flow.value shouldBe null
        reads shouldBe 0
        flow.filterNotNull().first() shouldBe listOf(1)

        advanceTimeBy(WarmFlows.KEEP_READING_MS + 1)
        runCurrent()
        source.subscriptionCount.value shouldBe 0
        source.value = listOf(1, 2)
        runCurrent()
        flow.value shouldBe listOf(1)

        val viewer = backgroundScope.launch { flow.collect {} }
        runCurrent()
        flow.value shouldBe listOf(1, 2)
        reads shouldBe 2
        viewer.cancel()
    }

    @Test
    fun `a key is read once for everyone`() = runTest {
        val warm = WarmFlows(backgroundScope)
        val first = warm.get("a") { MutableStateFlow(1) }
        (warm.get("a") { MutableStateFlow(2) } === first) shouldBe true
    }
}
