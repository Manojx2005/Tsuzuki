package eu.kanade.tachiyomi.ui.reader.viewer.text.textview

import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.text.Html
import android.text.SpannableStringBuilder
import android.util.Base64
import android.widget.TextView
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.ViewCompat
import coil3.asDrawable
import coil3.imageLoader
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import eu.kanade.tachiyomi.jsplugin.source.JsSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.tsuzuki.reader.FailedPictureDrawable
import eu.kanade.tachiyomi.tsuzuki.reader.FailedPictureLook
import eu.kanade.tachiyomi.tsuzuki.reader.NovelIllustration
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.loader.PageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import logcat.logcat
import coil3.size.Dimension as CoilDimension
import coil3.size.Size as CoilSize

internal class NovelImageGetter(
    private val activity: ReaderActivity,
    private val scope: CoroutineScope,
    contentWidthPx: Int,
    private val pageLoader: PageLoader?,
    private val look: () -> FailedPictureLook,
    private val resolveView: (Drawable) -> TextView?,
) : Html.ImageGetter {

    private val capturedContentWidth: Int =
        contentWidthPx.takeIf { it > 0 } ?: activity.resources.displayMetrics.widthPixels

    private val recomputeJobs = mutableMapOf<TextView, Job>()

    // Chunk views that received an image; recomputed in one batch once all loads finish.
    private val dirtyViews = java.util.concurrent.ConcurrentHashMap.newKeySet<TextView>()

    private class Picture(val source: String?, val wrapper: NovelIllustration)
    private val pendingLoads = mutableListOf<Picture>()

    private val outstandingLoads = java.util.concurrent.atomic.AtomicInteger(0)

    override fun getDrawable(source: String?): Drawable {
        val wrapper = NovelIllustration()

        val placeholderHeight = (200 * activity.resources.displayMetrics.density).toInt()
        val placeholder = android.graphics.Color.LTGRAY.toDrawable()
        placeholder.setBounds(0, 0, capturedContentWidth, placeholderHeight)
        wrapper.image = placeholder
        wrapper.setBounds(0, 0, capturedContentWidth, placeholderHeight)

        val picture = Picture(source, wrapper)
        when {
            source != null && source.startsWith("data:") -> showPicture(decodeBase64InlineImage(source), picture)
            source != null && LOADABLE_PREFIXES.any(source::startsWith) -> pendingLoads.add(picture)
            else -> {
                logcat(LogPriority.DEBUG) { "Skipping non-URL image source: $source" }
                showPicture(null, picture)
            }
        }
        return wrapper
    }

    // must run on Main
    fun startLoading() {
        outstandingLoads.set(pendingLoads.size)
        pendingLoads.forEach { load(it) }
        pendingLoads.clear()
    }

    private fun load(picture: Picture, wait: Long = 0L) {
        scope.launch {
            try {
                delay(wait)
                val drawable = try {
                    loadDrawable(picture.source.orEmpty())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logcat(LogPriority.DEBUG) { "Failed to load image in novel reader: ${e.message}" }
                    null
                }
                showPicture(drawable, picture)
                resolveView(picture.wrapper)?.let {
                    it.invalidate()
                    // Recompute is batched in onLoadFinished once outstanding loads reach zero.
                    dirtyViews.add(it)
                    updateRetryAction(it, picture)
                }
            } finally {
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) { onLoadFinished() }
            }
        }
    }

    // must run on Main
    private fun retry(picture: Picture) {
        val failure = picture.wrapper.failure?.takeUnless { it.isRetrying } ?: return
        failure.isRetrying = true
        resolveView(picture.wrapper)?.invalidate()
        outstandingLoads.incrementAndGet()
        // Long enough to see that the tap did something when the answer is immediate.
        load(picture, RETRY_FEEDBACK_MS)
    }

    private suspend fun loadDrawable(source: String): Drawable? = when {
        source.startsWith("tsundoku-novel-image://") -> loadFromPageLoader(source)
        source.startsWith("http://") || source.startsWith("https://") -> loadFromNetwork(source)
        source.startsWith("//") -> loadFromNetwork("https:$source")
        else -> null
    }

    /** Null, or a picture without a size, shows the box that offers to try again. */
    private fun showPicture(drawable: Drawable?, picture: Picture) {
        val wrapper = picture.wrapper
        val loaded = drawable?.takeIf { it.intrinsicWidth > 0 && it.intrinsicHeight > 0 }
        wrapper.image = loaded ?: FailedPictureDrawable(activity, look) { retry(picture) }
        wrapper.fitToWidth(wrapper.bounds.width().coerceAtLeast(1))
    }

    // A picture is one character of the text, so screen readers get the retry as an action of its text block.
    private fun updateRetryAction(view: TextView, picture: Picture) {
        val failure = picture.wrapper.failure
        val action = retryActions.remove(picture)
        if (action != null) ViewCompat.removeAccessibilityAction(view, action)
        if (failure != null) {
            retryActions[picture] = ViewCompat.addAccessibilityAction(view, failure.retryLabel) { _, _ ->
                retry(picture)
                true
            }
        }
    }

    private val retryActions = mutableMapOf<Picture, Int>()

    private fun decodeBase64InlineImage(source: String): Drawable? = try {
        val bytes = Base64.decode(source.substringAfter(',', ""), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.toDrawable(activity.resources)
    } catch (e: Exception) {
        logcat(LogPriority.DEBUG) { "Failed to decode base64 image: ${e.message}" }
        null
    }

    private suspend fun loadFromPageLoader(source: String): Drawable? = withContext(Dispatchers.IO) {
        val imagePath = android.net.Uri.decode(source.removePrefix("tsundoku-novel-image://"))
        val bytes = pageLoader?.getPageDataStream(imagePath)?.use { it.readBytes() } ?: return@withContext null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeForWidth(boundsOpts.outWidth)
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.toDrawable(activity.resources)
    }

    private val refererUrl: String? by lazy {
        when (val source = activity.viewModel.getSource()) {
            is JsSource -> source.baseUrl.takeIf { it.isNotBlank() }?.let { "$it/" }
            is HttpSource -> "${source.baseUrl.trimEnd('/')}/"
            else -> null
        }
    }

    private suspend fun loadFromNetwork(imageUrl: String): Drawable? {
        val headers = NetworkHeaders.Builder().apply {
            set("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8")
            refererUrl?.let { set("Referer", it) }
        }.build()
        val request = ImageRequest.Builder(activity)
            .data(imageUrl)
            .httpHeaders(headers)
            .size(CoilSize(CoilDimension.Pixels(capturedContentWidth), CoilDimension.Undefined))
            .build()
        return activity.imageLoader.execute(request).image?.asDrawable(activity.resources)
    }

    private fun onLoadFinished() {
        if (outstandingLoads.decrementAndGet() <= 0) {
            val views = dirtyViews.toList()
            dirtyViews.clear()
            views.forEach { scheduleRecompute(it) }
        }
    }

    private fun scheduleRecompute(textView: TextView) {
        recomputeJobs.remove(textView)?.cancel()
        val job = scope.launch(Dispatchers.Main) {
            delay(RECOMPUTE_DEBOUNCE_MS)
            if (!textView.isAttachedToWindow) return@launch
            val snapshot = textView.text ?: return@launch
            // Reflow after the batched loads and keep image span metrics responsive to the pane.
            textView.text = SpannableStringBuilder(snapshot)
        }
        recomputeJobs[textView] = job
        job.invokeOnCompletion { recomputeJobs.remove(textView, job) }
    }

    private fun sampleSizeForWidth(srcWidth: Int): Int {
        if (srcWidth <= 0 || capturedContentWidth <= 0) return 1
        var s = 1
        while (srcWidth / (s * 2) >= capturedContentWidth) s *= 2
        return s
    }

    companion object {
        private const val RECOMPUTE_DEBOUNCE_MS = 50L
        private const val RETRY_FEEDBACK_MS = 300L
        private val LOADABLE_PREFIXES = listOf("tsundoku-novel-image://", "http://", "https://", "//")
    }
}
