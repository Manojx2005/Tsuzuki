package eu.kanade.tachiyomi.ui.reader.loader

import eu.kanade.tachiyomi.data.cache.ChapterCache
import eu.kanade.tachiyomi.data.database.models.toDomainChapter
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.PriorityBlockingQueue
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.math.min

/**
 * Loader used to load chapters from an online source.
 */
internal class HttpPageLoader(
    private val chapter: ReaderChapter,
    private val source: HttpSource,
    private val chapterCache: ChapterCache = Injekt.get(),
) : PageLoader() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * A queue used to manage requests one by one while allowing priorities.
     */
    private val queue = PriorityBlockingQueue<PriorityPage>()

    private val preloadSize = 4

    /** The loads in flight, by page index: the queue's, one at a time, and those of selected pages. */
    private val loading = HashMap<Int, Job>()

    /** The page being read. */
    @Volatile
    private var selectedIndex = -1

    init {
        scope.launchIO {
            flow {
                while (true) {
                    emit(runInterruptible { queue.take() })
                }
            }
                .collect { request ->
                    val job = startLoading(request.page, force = request.priority == PriorityPage.RETRY)
                    job?.join()
                    if (job?.isCancelled == true) requeue(request)
                }
        }
    }

    override var isLocal: Boolean = false

    /**
     * Returns the page list for a chapter. It tries to return the page list from the local cache,
     * otherwise fallbacks to network.
     */
    override suspend fun getPages(): List<ReaderPage> {
        val pages = if (source.isNovelSource()) {
            // Novel page text is @Transient, so the page-list cache always returns pages
            // with text=null. Always fetch fresh so internalLoadPage sees the text.
            source.getPageList(chapter.chapter)
        } else {
            try {
                chapterCache.getPageListFromCache(chapter.chapter.toDomainChapter()!!)
            } catch (e: Throwable) {
                if (e is CancellationException) {
                    throw e
                }
                source.getPageList(chapter.chapter)
            }
        }
        return pages.mapIndexed { index, page ->
            // Don't trust sources and use our own indexing
            ReaderPage(index, page.url, page.imageUrl, page.text)
        }
    }

    /**
     * Loads a page through the queue. Handles re-enqueueing pages if they were evicted from the cache.
     */
    override suspend fun loadPage(page: ReaderPage) = withIOContext {
        // Nothing loads once recycled, so a page put back in the queue below would stay there
        if (isRecycled) return@withIOContext

        val imageUrl = page.imageUrl

        // Check if the image has been deleted
        if (page.status == Page.State.Ready && imageUrl != null && !chapterCache.isImageInCache(imageUrl)) {
            page.status = Page.State.Queue
        }

        // Automatically retry failed pages when subscribed to this page
        if (page.status is Page.State.Error) {
            page.status = Page.State.Queue
        }

        val queuedPages = mutableListOf<PriorityPage>()
        if (page.status == Page.State.Queue) {
            queuedPages += PriorityPage(page, PriorityPage.DEFAULT).also { queue.offer(it) }
        }
        queuedPages += preloadNextPages(page, preloadSize)

        suspendCancellableCoroutine<Nothing> { continuation ->
            continuation.invokeOnCancellation {
                queuedPages.forEach {
                    it.isWanted = false
                    if (it.page.status == Page.State.Queue) {
                        queue.remove(it)
                    }
                }
            }
        }
    }

    private val novelFetches = ConcurrentHashMap<ReaderPage, Job>()

    // Off the serial worker: a fetch that doesn't return would otherwise hold back its own retry and every
    // other page. A retry replaces the attempt still running for its page.
    private fun launchNovelFetch(page: ReaderPage) {
        val attempt = page.claimLoad(Page.State.Queue) ?: return
        novelFetches.remove(page)?.cancel()
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val text = source.fetchPageText(page)
                page.publishIfOwner(attempt, Page.State.Ready) { page.text = text }
            } catch (e: Throwable) {
                // Cancelled by recycle, nothing loads the page again; a retry's cancellation of this attempt
                // no longer owns the page and leaves it alone.
                page.publishIfOwner(attempt, Page.State.Error(e))
                if (e is CancellationException) throw e
            }
        }
        novelFetches[page] = job
        job.invokeOnCompletion { cause ->
            novelFetches.remove(page, job)
            // A fetch cancelled before its body ran never reached its own catch.
            if (cause != null) {
                synchronized(page) {
                    if (page.loadAttempt == attempt && page.status == Page.State.LoadPage) {
                        page.status = Page.State.Error(cause)
                    }
                }
            }
        }
        job.start()
    }

    /**
     * Loads the page being read at once, without waiting for the queue, and drops the loads far from it so they don't
     * hold up the queue or take its bandwidth.
     */
    override fun onPageSelected(page: ReaderPage) {
        // A novel chapter is one page, which its viewer loads itself
        if (selectedIndex == page.index || source.isNovelSource()) return
        selectedIndex = page.index

        val near = page.index - 1..page.index + preloadSize
        synchronized(loading) { loading.filterKeys { it !in near }.values.toList() }.forEach { it.cancel() }

        if (page.status is Page.State.Error) {
            page.status = Page.State.Queue
        }
        scope.launch {
            // Again if an earlier selection had just cancelled it
            while (selectedIndex == page.index) {
                val job = startLoading(page) ?: break
                job.join()
                if (!job.isCancelled) break
            }
        }
    }

    /**
     * Starts loading [page], or returns the load already in flight for it. Null if there is nothing to load.
     */
    private fun startLoading(page: ReaderPage, force: Boolean = false): Job? {
        return synchronized(loading) {
            loading[page.index]?.takeIf { !it.isCompleted }?.let { return it }
            if (!force && page.status != Page.State.Queue) return null
            scope.launch { internalLoadPage(page, force) }.also { loading[page.index] = it }
        }
    }

    /**
     * Puts back a page whose load was dropped, as long as something on screen still waits for it.
     */
    private fun requeue(request: PriorityPage) {
        if (!request.isWanted) return
        request.wasDropped = true
        queue.offer(request)
        // Unwanted in between, after its owner looked for it in the queue
        if (!request.isWanted) queue.remove(request)
    }

    /**
     * Retries a page. This method is only called from user interaction on the viewer.
     */
    override fun retryPage(page: ReaderPage) {
        val status = page.status
        if (status is Page.State.Error) {
            page.tryClaim(status, Page.State.Queue)
        }
        queue.offer(PriorityPage(page, PriorityPage.RETRY))
    }

    override fun recycle() {
        super.recycle()
        scope.cancel()
        queue.clear()

        // Cache current page list progress for online chapters to allow a faster reopen
        chapter.pages?.let { pages ->
            launchIO {
                try {
                    // Convert to pages without reader information
                    val pagesToSave = pages.map { Page(it.index, it.url, it.imageUrl) }
                    chapterCache.putPageListToCache(chapter.chapter.toDomainChapter()!!, pagesToSave)
                } catch (e: Throwable) {
                    if (e is CancellationException) {
                        throw e
                    }
                }
            }
        }
    }

    /**
     * Preloads the given [amount] of pages after the [currentPage] with a lower priority.
     *
     * @return a list of [PriorityPage] that were added to the [queue]
     */
    private fun preloadNextPages(currentPage: ReaderPage, amount: Int): List<PriorityPage> {
        val pageIndex = currentPage.index
        val pages = currentPage.chapter.pages ?: return emptyList()
        if (pageIndex == pages.lastIndex) return emptyList()

        return pages
            .subList(pageIndex + 1, min(pageIndex + 1 + amount, pages.size))
            .mapNotNull {
                if (it.status == Page.State.Queue) {
                    PriorityPage(it, PriorityPage.ADJACENT).apply { queue.offer(this) }
                } else {
                    null
                }
            }
    }

    /**
     * Loads the page, retrieving the image URL and downloading the image if necessary.
     * Downloaded images are stored in the chapter cache.
     * For novel sources, fetches the text content instead.
     *
     * @param page the page whose source image has to be downloaded.
     */
    private suspend fun internalLoadPage(page: ReaderPage, force: Boolean) {
        try {
            val isNovel = source.isNovelSource()
            val hasActualImageUrl = !page.imageUrl.isNullOrEmpty()
            val hasTextData = !page.text.isNullOrEmpty()

            if (hasTextData) {
                page.status = Page.State.Ready
                return
            }

            // Novel sources can still serve image pages; only pages without an
            // image URL go through fetchPageText.
            val treatAsNovel = isNovel && !hasActualImageUrl

            if (treatAsNovel) {
                launchNovelFetch(page)
                return
            }

            // Manga path (matches mihon baseline).
            if (page.imageUrl.isNullOrEmpty()) {
                page.status = Page.State.LoadPage
                page.imageUrl = source.getImageUrl(page)
            }
            val imageUrl = page.imageUrl!!

            if (force || !chapterCache.isImageInCache(imageUrl)) {
                page.status = Page.State.DownloadImage
                val imageResponse = source.getImage(page)
                chapterCache.putImageToCache(imageUrl, imageResponse)
            }

            page.stream = { chapterCache.getImageFile(imageUrl).inputStream() }
            page.status = Page.State.Ready
        } catch (e: Throwable) {
            // The type of the error doesn't tell: cancelling the call fails its read with an IOException, while a
            // source's own timeout is a CancellationException
            if (!currentCoroutineContext().isActive) {
                // Dropped, not failed: left in any other state, no later request would load it. Once recycled nothing
                // loads it any more, so whoever still waits for it is told.
                page.status = if (isRecycled) Page.State.Error(e) else Page.State.Queue
                currentCoroutineContext().ensureActive()
            }
            page.status = Page.State.Error(e)
        }
    }
}

/**
 * Data class used to keep ordering of pages in order to maintain priority.
 */
@OptIn(ExperimentalAtomicApi::class)
private class PriorityPage(
    val page: ReaderPage,
    val priority: Int,
) : Comparable<PriorityPage> {
    companion object {
        private val idGenerator = AtomicInt(0)

        const val RETRY = 2
        const val DEFAULT = 1
        const val ADJACENT = 0
    }

    private val identifier = idGenerator.incrementAndFetch()

    /** False once the viewer that asked for the page is gone. */
    @Volatile
    var isWanted = true

    /** Dropped for the page being read, so it waits behind the others. Only changed while outside the queue. */
    @Volatile
    var wasDropped = false

    override fun compareTo(other: PriorityPage): Int {
        if (wasDropped != other.wasDropped) return wasDropped.compareTo(other.wasDropped)
        val p = other.priority.compareTo(priority)
        return if (p != 0) p else identifier.compareTo(other.identifier)
    }
}
