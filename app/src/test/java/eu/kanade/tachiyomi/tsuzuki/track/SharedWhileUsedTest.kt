package eu.kanade.tachiyomi.tsuzuki.track

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SharedWhileUsedTest {

    @Test
    fun `screens share one listener and all see a change`() = runTest {
        val signedIn = MutableStateFlow(1)
        var started = 0
        val shared = flow {
            started++
            signedIn.collect { emit(it) }
        }.sharedWhileUsed(backgroundScope)
        val library = mutableListOf<Int>()
        val book = mutableListOf<Int>()
        backgroundScope.launch { shared.collect { library += it } }
        runCurrent()
        val page = backgroundScope.launch { shared.collect { book += it } }
        runCurrent()

        signedIn.value = 2
        runCurrent()
        page.cancel()
        signedIn.value = 3
        runCurrent()

        started shouldBe 1
        library shouldBe listOf(1, 2, 3)
        book shouldBe listOf(1, 2)
    }

    @Test
    fun `a later screen gets the current state, not the one from before`() = runTest {
        val signedIn = MutableStateFlow(1)
        val shared = flow { signedIn.collect { emit(it) } }.sharedWhileUsed(backgroundScope)
        shared.first() shouldBe 1

        advanceTimeBy(6_000)
        signedIn.value = 2

        shared.first() shouldBe 2
    }
}
