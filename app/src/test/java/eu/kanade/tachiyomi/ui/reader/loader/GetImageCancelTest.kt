package eu.kanade.tachiyomi.ui.reader.loader

import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket

class GetImageCancelTest {
    @Test
    fun `cancelling ends a picture that stopped arriving`() = runBlocking {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val serving = launch(Dispatchers.IO) {
                val socket = server.accept()
                socket.getInputStream().read(ByteArray(1024))
                // Promises more than it ever sends
                socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\nabc".toByteArray())
            }
            val source = object : HttpSource() {
                override val name = "Test"
                override val baseUrl = "http://127.0.0.1:${server.localPort}"
                override val lang = "en"
                override val supportsLatest = false
                override val client = OkHttpClient()
                override fun headersBuilder() = Headers.Builder()
            }
            val answered = CompletableDeferred<Unit>()
            val reading = launch(Dispatchers.IO) {
                source.getImage(Page(0, imageUrl = "${source.baseUrl}/1.jpg")).use {
                    answered.complete(Unit)
                    // Cancelling the call fails the read, well before OkHttp's 10 second timeout would
                    assertThrows<IOException> { it.body.bytes() }
                }
            }

            withTimeout(5_000) {
                answered.await()
                reading.cancelAndJoin()
            }
            serving.cancelAndJoin()
        }
    }
}
