package eu.kanade.tachiyomi.tsuzuki.sourcehealth

import eu.kanade.tachiyomi.network.interceptor.CloudflareBypassException
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tachiyomi.core.common.tsuzuki.SourceHealthRequest
import tachiyomi.core.common.tsuzuki.forSourceHealth
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.ZoneOffset

class SourceHealthStoreTest {
    private val now = 864_000_000L

    @Test
    fun `one failure preserves working state two failures mark down and success resets it`() = runBlocking {
        val rows = linkedMapOf<SourceHealthRequest, String>()
        val book = SourceHealthRequest(1)
        val anime = SourceHealthRequest(1, anime = true)
        val store = savedHealthFixture(rows)
        store.record(book, SourceHealthSample(now, 1_000), ZoneOffset.UTC)
        store.record(anime, SourceHealthSample(now, 10_000), ZoneOffset.UTC)
        val failure = SourceHealthFailure(now + 20, SourceHealthError.HTTP, 503)
        store.record(book, SourceHealthSample(failure.at, 30_000, failure), ZoneOffset.UTC)
        assertEquals(SourceHealthStatus.WORKING, store.records.value.getValue(book).status(10))

        val repeat = failure.copy(at = now + 30)
        store.record(book, SourceHealthSample(repeat.at, 30_000, repeat), ZoneOffset.UTC)
        val reloaded = savedHealthFixture(rows)
        reloaded.ensureLoaded()
        assertEquals(SourceHealthStatus.DOWN, reloaded.records.value.getValue(book).status(10))
        assertEquals(1_000L, reloaded.records.value.getValue(book).averageMillis(10))
        assertEquals(now, reloaded.records.value.getValue(book).lastSuccessAt)
        assertEquals(repeat, reloaded.records.value.getValue(book).lastError)
        assertEquals(SourceHealthStatus.SLOW, reloaded.records.value.getValue(anime).status(10))

        reloaded.record(book, SourceHealthSample(now + 40, 500), ZoneOffset.UTC)
        assertEquals(SourceHealthStatus.WORKING, reloaded.records.value.getValue(book).status(10))
        assertEquals(0, reloaded.records.value.getValue(book).consecutiveFailures)
    }

    @Test
    fun `separated failures do not count as a consecutive outage`() {
        val first = SourceHealthFailure(now, SourceHealthError.NETWORK)
        val second = first.copy(at = now + 2 * 86_400_000L)
        val health = SourceHealth()
            .add(SourceHealthSample(first.at, 100, first), 10)
            .add(SourceHealthSample(second.at, 100, second), 12)

        assertEquals(SourceHealthStatus.UNKNOWN, health.status(12))
    }

    @Test
    fun `late failure writes preserve recovery and the seven day history rolls over`() {
        val newer = SourceHealthSample(now + 5, 500)
        val older = SourceHealthSample(now, 6_000, SourceHealthFailure(now, SourceHealthError.TIMEOUT))
        val health = SourceHealth().add(newer, 10).add(older, 10)
        assertEquals(SourceHealthStatus.WORKING, health.status(10))
        assertEquals(
            listOf(null, null, null, null, null, null, SourceHealthStatus.WORKING),
            health.recentDays(10).map {
                it?.status
            },
        )
        assertEquals(SourceHealthStatus.UNKNOWN, health.status(17))
        assertNull(health.averageMillis(17))
        assertEquals(listOf(17L), health.add(newer.copy(at = now + 7 * 86_400_000L), 17).days.map { it.day })
    }

    @Test
    fun `tags are per request and stay out of HTTP headers`() {
        val request = Request.Builder().url("https://example.invalid").build()
        val first = request.forSourceHealth(1)
        val second = request.forSourceHealth(2)
        assertNull(request.tag(SourceHealthRequest::class.java))
        assertEquals(1L, first.tag(SourceHealthRequest::class.java)?.sourceId)
        assertEquals(2L, second.tag(SourceHealthRequest::class.java)?.sourceId)
        assertEquals(request.headers, first.headers)
    }

    @Test
    fun `network error categories use typed causes`() {
        assertEquals(SourceHealthError.CLOUDFLARE, classifySourceHealthError(IOException(CloudflareBypassException())))
        assertEquals(SourceHealthError.TIMEOUT, classifySourceHealthError(SocketTimeoutException()))
        assertEquals(SourceHealthError.NETWORK, classifySourceHealthError(IOException()))
    }
}

internal fun savedHealthFixture(rows: MutableMap<SourceHealthRequest, String> = mutableMapOf()) =
    SourceHealthStore(load = { rows.toMap() }, persist = { key, json -> rows[key] = json })
