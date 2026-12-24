package eu.kanade.tachiyomi.tsuzuki.sourcehealth

import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import tachiyomi.core.common.tsuzuki.SourceHealthRequest
import tachiyomi.core.common.tsuzuki.forSourceHealth
import tachiyomi.core.common.tsuzuki.sourceHealthCallTags
import tachiyomi.core.common.tsuzuki.withSourceHealthRequest
import java.io.IOException

class SourceHealthInterceptorTest {
    private val store = savedHealthFixture()

    private fun record(id: Long, anime: Boolean = false): SourceHealth =
        store.records.value[SourceHealthRequest(id, anime)] ?: SourceHealth()

    @Test
    fun `direct calls on a shared host keep their source across dispatchers`() = runBlocking {
        coroutineScope {
            val client = testClient(this).newBuilder().build()
            val first = async {
                withSourceHealthRequest(1) {
                    withContext(Dispatchers.Default) { client.newCall(request("ok")).await().close() }
                }
            }
            val second = async {
                withSourceHealthRequest(2) { client.newCall(request("unavailable")).await().close() }
            }
            first.await()
            second.await()
            client.newCall(request("ok")).await().close()
        }
        assertEquals(1L, record(1).days.single().successfulRequests)
        assertEquals(503, record(2).lastError?.httpCode)
        assertEquals(0L, record(2).lastSuccessAt)
    }

    @Test
    fun `explicit request tag takes precedence over ambient source`() = runBlocking {
        coroutineScope {
            val client = testClient(this)
            withSourceHealthRequest(1) {
                client.newCall(request("ok").forSourceHealth(2)).execute().close()
            }
        }
        assertEquals(SourceHealth(), record(1))
        assertEquals(1L, record(2).days.single().successfulRequests)
    }

    @Test
    fun `cache only synthetic and cancelled calls leave no measurement`() = runBlocking {
        coroutineScope {
            val client = testClient(this)
            withSourceHealthRequest(1) {
                client.newCall(request("cached")).execute().close()
                client.newCall(request("synthetic")).execute().close()
                val cacheMiss = request("cache-miss").newBuilder().cacheControl(CacheControl.FORCE_CACHE).build()
                client.newCall(cacheMiss).execute().close()
                assertThrows(IOException::class.java) {
                    client.newCall(request("cancelled")).execute().close()
                }
            }
        }
        assertEquals(SourceHealth(), record(1))
    }

    @Test
    fun `failures while offline do not count for mixed media and an anime tag is independent`() = runBlocking {
        coroutineScope {
            val offline = testClient(this, isOnline = { false })
            repeat(3) {
                offline.newCall(request("unavailable").forSourceHealth(1, anime = true)).execute().close()
            }
        }
        assertEquals(SourceHealth(), record(1, anime = true))
        coroutineScope {
            val online = testClient(this)
            online.newCall(request("ok").forSourceHealth(1)).execute().close()
            repeat(2) {
                withSourceHealthRequest(1, anime = true) {
                    online.newCall(request("unavailable")).execute().close()
                }
            }
        }
        assertEquals(1L, record(1).days.single().successfulRequests)
        assertEquals(2, record(1, anime = true).consecutiveFailures)
    }

    @Test
    fun `removed books and rate limits do not count but a missing list does`() = runBlocking {
        coroutineScope {
            val client = testClient(this)
            repeat(2) {
                client.newCall(request("missing").forSourceHealth(1)).execute().close()
                withSourceHealthRequest(1) { client.newCall(request("missing")).execute().close() }
                client.newCall(request("busy").forSourceHealth(1, listing = true)).execute().close()
                client.newCall(request("missing").forSourceHealth(2, listing = true)).execute().close()
                withSourceHealthRequest(3, listing = true) { client.newCall(request("missing")).execute().close() }
            }
        }
        assertEquals(SourceHealth(), record(1))
        assertEquals(2, record(2).consecutiveFailures)
        assertEquals(404, record(3).lastError?.httpCode)
        assertEquals(2, record(3).consecutiveFailures)
    }

    private fun request(path: String): Request = Request.Builder().url("https://example.invalid/$path").build()

    private fun testClient(
        scope: CoroutineScope,
        isOnline: () -> Boolean = {
            true
        },
    ): OkHttpClient = OkHttpClient.Builder()
        .eventListenerFactory(sourceHealthCallTags)
        .addInterceptor(SourceHealthInterceptor(store, scope, isOnline))
        .addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.pathSegments.single()
            val code = when (path) {
                "unavailable" -> 503
                "cache-miss" -> 504
                "missing" -> 404
                "busy" -> 429
                else -> 200
            }
            val response = Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("Fixture")
                .build()
            if (path == "cancelled") chain.call().cancel()
            response.newBuilder().body("".toResponseBody()).apply {
                when (path) {
                    "cached" -> cacheResponse(response)
                    "cache-miss", "synthetic" -> Unit
                    else -> networkResponse(response)
                }
            }.build()
        }
        .build()
}
