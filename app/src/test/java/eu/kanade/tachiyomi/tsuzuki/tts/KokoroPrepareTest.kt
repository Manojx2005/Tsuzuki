package eu.kanade.tachiyomi.tsuzuki.tts

import androidx.work.ListenableWorker
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.concurrent.thread

class KokoroPrepareTest {

    @Test
    fun `the listener's sentence gets the next free engine before chapters being prepared`() = runTest {
        val pool = PriorityPool(1)
        val order = mutableListOf<String>()
        val hold = CompletableDeferred<Unit>()
        launch { pool.use(PriorityPool.PREPARING) { hold.await() } }
        advanceUntilIdle()
        launch { pool.use(PriorityPool.PREPARING) { order += "prepare" } }
        launch { pool.use(PriorityPool.LISTENING) { order += "listen" } }
        advanceUntilIdle()
        hold.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("listen", "prepare"), order)
    }

    @Test
    fun `a cancelled waiter does not lose the engine`() = runTest {
        val pool = PriorityPool(1)
        val hold = CompletableDeferred<Unit>()
        launch { pool.use(0) { hold.await() } }
        advanceUntilIdle()
        val waiter = launch { pool.use(0) { } }
        advanceUntilIdle()
        waiter.cancel()
        hold.complete(Unit)
        advanceUntilIdle()
        var ran = false
        pool.use(0) { ran = true }
        assertTrue(ran)
    }

    @Test
    fun `saved audio reads back the same samples within 16-bit precision`(@TempDir dir: File) {
        val cache = KokoroAudioCache(dir)
        val key = cache.key("pack", 1, 1.0f, "The quiet morning began.")
        assertFalse(cache.contains(key))
        val samples = floatArrayOf(0f, 0.5f, -0.5f, 1f, -1f)
        cache.write(key, PcmAudio(samples, 24_000))
        val read = checkNotNull(cache.read(key))
        assertEquals(24_000, read.sampleRate)
        assertArrayEquals(samples, read.samples, 1e-4f)
        assertTrue(cache.key("pack", 2, 1.0f, "The quiet morning began.") != key)
        assertTrue(cache.key("pack", 1, 1.2f, "The quiet morning began.") != key)
    }

    @Test
    fun `the oldest saved audio goes first when the cache is full`(@TempDir dir: File) {
        val cache = KokoroAudioCache(dir, maxBytes = 300)
        val first = cache.key("p", 0, 1f, "a")
        val second = cache.key("p", 0, 1f, "b")
        cache.write(first, PcmAudio(FloatArray(100), 24_000))
        File(dir, "$first.pcm").setLastModified(1_000)
        cache.write(second, PcmAudio(FloatArray(100), 24_000))
        cache.trim()
        assertNull(cache.read(first))
        assertTrue(cache.contains(second))
        cache.clear()
        assertEquals(0L, cache.sizeBytes())
    }

    @Test
    fun `a chapter that could not be prepared does not drop the requests behind it`() {
        assertTrue(kokoroPrepared(failed = 1) is ListenableWorker.Result.Success)
        assertTrue(kokoroPrepared(failed = 0) is ListenableWorker.Result.Success)
    }

    @Test
    fun `audio saved while listening keeps to the limit too`(@TempDir dir: File) {
        val cache = KokoroAudioCache(dir, maxBytes = 1_000)
        repeat(20) { cache.write(cache.key("p", 0, 1f, "line $it"), PcmAudio(FloatArray(100), 24_000)) }
        assertTrue(cache.sizeBytes() <= 1_000)
        assertTrue(cache.sizeBytes() > 0)
    }

    @Test
    fun `damaged audio is removed so that it is made again`(@TempDir dir: File) {
        val cache = KokoroAudioCache(dir)
        val key = cache.key("p", 0, 1f, "a")
        File(dir, "$key.pcm").writeBytes(ByteArray(64))
        assertNull(cache.read(key))
        assertFalse(cache.contains(key))
    }

    @Test
    fun `the same line saved from several threads at once stays whole`(@TempDir dir: File) {
        val cache = KokoroAudioCache(dir)
        val key = cache.key("p", 0, 1f, "a")
        val samples = FloatArray(50_000) { 0.5f }
        List(8) { thread { cache.write(key, PcmAudio(samples, 24_000)) } }.forEach { it.join() }
        assertArrayEquals(samples, checkNotNull(cache.read(key)).samples, 1e-4f)
        assertEquals(listOf("$key.pcm"), dir.list()?.toList())
    }

    @Test
    fun `pieces synthesized side by side still play in order`() = runTest {
        val played = mutableListOf<String>()
        val chunks = listOf("First sentence here. Second sentence here. Third sentence here.")
        playNeuralChunks(
            chunks = chunks,
            firstIndex = 0,
            synthesize = { text ->
                // The first piece is the slowest, so a naive pipeline would play them out of order.
                delay(if (text.startsWith("First")) 300 else 10)
                text
            },
            play = { played += it },
            onStart = {},
            onDone = {},
            onFailure = { _, error -> throw error },
            parallelism = 2,
        )
        assertEquals(listOf("First sentence here.", "Second sentence here.", "Third sentence here."), played)
    }

    @Test
    fun `long sentences start at a clause only while the read-ahead warms up`() = runTest {
        val long = "When the lights along the shore grew dim, the people who had waited on the pier began walking slowly home."
        val played = mutableListOf<String>()
        playNeuralChunks(
            chunks = List(NEURAL_WARM_UP_PIECES + 2) { long },
            firstIndex = 0,
            synthesize = { it },
            play = { played += it },
            onStart = {},
            onDone = {},
            onFailure = { _, error -> throw error },
        )
        assertEquals("When the lights along the shore grew dim,", played.first())
        assertEquals(long, played.last())
        // Each cut sentence uses two of the warm-up pieces; every later sentence plays whole.
        assertEquals(NEURAL_WARM_UP_PIECES + 2 - NEURAL_WARM_UP_PIECES / 2, played.count { it == long })
    }

    @Test
    fun `a ready opening sentence is played whole instead of cut at a clause`() = runTest {
        val line = "When the lights along the shore grew dim, the people who had waited on the pier began walking slowly home."
        val played = mutableListOf<String>()
        playNeuralChunks(
            chunks = listOf(line),
            firstIndex = 0,
            synthesize = { it },
            play = { played += it },
            onStart = {},
            onDone = {},
            onFailure = { _, error -> throw error },
            isReady = { it == line },
        )
        assertEquals(listOf(line), played)
    }
}
