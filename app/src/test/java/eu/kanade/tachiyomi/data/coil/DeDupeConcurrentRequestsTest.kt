package eu.kanade.tachiyomi.data.coil

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeDupeConcurrentRequestsTest {

    @Test
    fun `the others wait and are served from what the first one saved`() = runTest {
        val requests = DeDupeConcurrentRequests<String>()
        val answer = CompletableDeferred<Unit>()
        var saved: String? = null
        var downloads = 0
        val load: suspend () -> String = {
            saved ?: run {
                downloads++
                answer.await()
                "cover".also { saved = it }
            }
        }

        val rows = List(5) { async { requests.apply("url", load) } }
        runCurrent()
        answer.complete(Unit)

        rows.awaitAll() shouldBe List(5) { "cover" }
        downloads shouldBe 1
    }

    @Test
    fun `another one takes over when the first is cancelled`() = runTest {
        val requests = DeDupeConcurrentRequests<Int>()
        val first = async { requests.apply("url") { CompletableDeferred<Int>().await() } }
        runCurrent()
        val second = async { requests.apply("url") { 2 } }
        runCurrent()
        second.isCompleted shouldBe false

        first.cancel()

        second.await() shouldBe 2
    }

    @Test
    fun `different covers don't wait for each other`() = runTest {
        val requests = DeDupeConcurrentRequests<Int>()
        val stuck = async { requests.apply("a") { CompletableDeferred<Int>().await() } }
        runCurrent()

        requests.apply("b") { 2 } shouldBe 2
        stuck.cancel()
    }
}
