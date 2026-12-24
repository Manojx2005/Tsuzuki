package eu.kanade.tachiyomi.tsuzuki.sourcehealth

import eu.kanade.tachiyomi.network.interceptor.CloudflareBypassException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import logcat.LogPriority
import okhttp3.Interceptor
import okhttp3.Response
import tachiyomi.core.common.tsuzuki.SourceHealthRequest
import tachiyomi.core.common.tsuzuki.SourceListingRequest
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import java.io.InterruptedIOException
import kotlin.time.TimeSource

private const val TOO_MANY_REQUESTS = 429
private val PAGE_MISSING = setOf(404, 410)

internal class SourceHealthInterceptor(
    private val store: SourceHealthStore,
    private val scope: CoroutineScope,
    private val isOnline: () -> Boolean,
) : Interceptor {
    private val measurementOrder = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val call = chain.call()
        val source = request.tag(SourceHealthRequest::class.java)
            ?: call.tag(SourceHealthRequest::class.java)
        if (source == null || request.cacheControl.onlyIfCached) return chain.proceed(request)
        val listing = request.tag(SourceListingRequest::class.java) ?: call.tag(SourceListingRequest::class.java)
        val start = TimeSource.Monotonic.markNow()
        val onlineAtStart = isOnline()

        fun record(error: SourceHealthError? = null, httpCode: Int? = null) {
            if (error != null && (!onlineAtStart || !isOnline())) return
            // Claim a place in the store's queue before another completion can overtake this sample.
            synchronized(measurementOrder) {
                val at = System.currentTimeMillis()
                val failure = error?.let { SourceHealthFailure(at, it, httpCode) }
                val sample = SourceHealthSample(at, start.elapsedNow().inWholeMilliseconds, failure)
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        store.record(source, sample)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        logcat(LogPriority.WARN) { "Could not save a source health measurement" }
                    }
                }
            }
        }

        return try {
            chain.proceed(request).also { response ->
                // Cache hits and synthetic responses have no measured network latency.
                if (response.networkResponse == null || call.isCanceled()) return@also
                when {
                    response.header("cf-mitigated") == "challenge" -> record(SourceHealthError.CLOUDFLARE)
                    response.isSuccessful -> record()
                    // The site works: it is asking this device to slow down.
                    response.code == TOO_MANY_REQUESTS -> Unit
                    // One removed book must not put its whole source down.
                    response.code in PAGE_MISSING && listing == null -> Unit
                    else -> record(SourceHealthError.HTTP, response.code)
                }
            }
        } catch (error: IOException) {
            if (!call.isCanceled()) record(classifySourceHealthError(error))
            throw error
        }
    }
}

internal fun classifySourceHealthError(error: IOException): SourceHealthError = when {
    generateSequence<Throwable>(error) {
        it.cause
    }.any { it is CloudflareBypassException } -> SourceHealthError.CLOUDFLARE
    error is InterruptedIOException -> SourceHealthError.TIMEOUT
    else -> SourceHealthError.NETWORK
}
