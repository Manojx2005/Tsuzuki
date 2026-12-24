package eu.kanade.tachiyomi.tsuzuki.anime.player

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Headers.Companion.headersOf
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket

class AnimeSeekDownloadTest {

    /** Answers one request with [response] and gives the request to [block]. */
    private fun <T> serving(response: String, block: suspend (Request, CompletableDeferred<String>) -> T): T =
        runBlocking {
            ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
                val received = CompletableDeferred<String>()
                val connection = async(Dispatchers.IO) {
                    server.accept().also { socket ->
                        val buffer = ByteArray(4_096)
                        val request = String(buffer, 0, socket.getInputStream().read(buffer))
                        socket.getOutputStream().write(response.toByteArray())
                        received.complete(request)
                    }
                }
                val request = Request.Builder().url("http://127.0.0.1:${server.localPort}/sheet.jpg")
                    .headers(headersOf("X-Fixture", "video")).build()
                withTimeout(5_000) { block(request, received) }.also { connection.await().close() }
            }
        }

    @Test
    fun `a sheet is fetched with the headers it was given`() {
        serving("HTTP/1.1 200 OK\r\nContent-Length: 3\r\n\r\nabc") { request, received ->
            String(OkHttpClient().downloadSeekSheet(request)) shouldBe "abc"
            received.await() shouldContain "X-Fixture: video"
        }
    }

    @Test
    fun `an error page is never read as a picture`() {
        assertThrows<IOException> {
            serving("HTTP/1.1 403 Forbidden\r\nContent-Length: 3\r\n\r\nabc") { request, _ ->
                OkHttpClient().downloadSeekSheet(request)
            }
        }.message shouldBe "HTTP 403"
    }

    @Test
    fun `cancelling ends a sheet that stopped arriving`() {
        // Promises more than it ever sends; OkHttp's own limit is 10 s.
        serving("HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\nabc") { request, received ->
            coroutineScope {
                val reading = launch(Dispatchers.IO) { OkHttpClient().downloadSeekSheet(request) }
                received.await()
                reading.cancelAndJoin()
            }
        }
    }
}
