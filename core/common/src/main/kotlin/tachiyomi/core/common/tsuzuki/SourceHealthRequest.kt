package tachiyomi.core.common.tsuzuki

import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Request

/** In-process metadata only. Never sent as an HTTP header. */
data class SourceHealthRequest(val sourceId: Long, val anime: Boolean = false)

/**
 * Marks a request for the site's own lists (popular, latest, search). Only there does "page not found" say something
 * about the source: anywhere else one book was removed.
 */
data object SourceListingRequest

fun Request.forSourceHealth(sourceId: Long, anime: Boolean = false, listing: Boolean = false): Request =
    newBuilder().tag(SourceHealthRequest::class.java, SourceHealthRequest(sourceId, anime))
        .tag(SourceListingRequest::class.java, SourceListingRequest.takeIf { listing })
        .build()

private class ActiveSource(val request: SourceHealthRequest, val listing: Boolean)

private val activeSource = ThreadLocal<ActiveSource>()

suspend fun <T> withSourceHealthRequest(
    sourceId: Long,
    anime: Boolean = false,
    listing: Boolean = false,
    block: suspend () -> T,
): T = withContext(activeSource.asContextElement(ActiveSource(SourceHealthRequest(sourceId, anime), listing))) {
    block()
}

val sourceHealthCallTags = EventListener.Factory { call ->
    val source = activeSource.get()
    if (source == null || call.request().tag(SourceHealthRequest::class.java) != null) {
        EventListener.NONE
    } else {
        // Capture when the extension creates the call. Tag it at start, once OkHttp has
        // initialized the call's tags and before dispatching it to its network executor.
        object : EventListener() {
            override fun callStart(call: Call) {
                call.tag(SourceHealthRequest::class.java) { source.request }
                if (source.listing) call.tag(SourceListingRequest::class.java) { SourceListingRequest }
            }
        }
    }
}
