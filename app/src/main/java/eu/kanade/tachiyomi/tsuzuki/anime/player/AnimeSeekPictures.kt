package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import eu.kanade.tachiyomi.animesource.model.TileInfo
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.callAnimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal sealed interface AnimeSeekPicture<out P> {
    /** Nothing to show: only the time. */
    data object None : AnimeSeekPicture<Nothing>

    /** A picture is on its way. */
    data object Loading : AnimeSeekPicture<Nothing>
    data class Ready<P>(val picture: P) : AnimeSeekPicture<P>
}

/**
 * P3.7: the picture for the place under the finger, for one video. [run] does all the work off the main thread and
 * loads only while [show] has a place. A sheet [S] keeps loading while the finger stays on it; moving to another
 * sheet, or letting go, cancels it, and at most one is loading at a time.
 */
internal class AnimeSeekPictures<S : Any, P : Any>(
    private val find: suspend () -> AnimeSeekTiles?,
    private val load: suspend (url: String) -> S?,
    private val crop: (S, TileInfo) -> P?,
    private val sizeOf: (S) -> Int,
    private val maxBytes: Int = MAX_CACHE_BYTES,
) {
    private val position = MutableStateFlow<Double?>(null)
    private val mutablePicture = MutableStateFlow<AnimeSeekPicture<P>>(AnimeSeekPicture.None)
    val picture = mutablePicture.asStateFlow()

    /** Least recently used first. */
    private val sheets = LinkedHashMap<String, S>(4, 0.75f, true)
    private val failures = mutableMapOf<String, Int>()

    /** The place under the finger in seconds; null once it lets go. */
    fun show(seconds: Double?) {
        position.value = seconds
    }

    suspend fun run() {
        val tiles = attempt("list") { find() } ?: return
        if (tiles.dropped > 0) AnimeLog.w("seek preview: left out ${tiles.dropped} unusable picture(s)")
        if (tiles.isEmpty) return
        val wanted = position.map { it?.let(tiles::at) }.distinctUntilChanged()
        wanted.map { it?.let(tiles::url) }.distinctUntilChanged().collectLatest { url ->
            val sheet = url?.let { sheets[it] ?: fetch(it) }
            if (sheet == null) {
                mutablePicture.value = AnimeSeekPicture.None
                return@collectLatest
            }
            var warned = false
            wanted.collect { tile ->
                if (tile == null || tiles.url(tile) != url) return@collect
                val cropped = attempt("crop", log = !warned) {
                    crop(sheet, tile) ?: throw IOException("The picture lies outside its sheet")
                }
                if (cropped == null) warned = true
                mutablePicture.value = cropped?.let { AnimeSeekPicture.Ready(it) } ?: AnimeSeekPicture.None
            }
        }
    }

    private suspend fun fetch(url: String): S? {
        val failed = failures[url] ?: 0
        if (failed >= MAX_ATTEMPTS) return null
        mutablePicture.value = AnimeSeekPicture.Loading
        // A finger passing over many sheets asks for none of them.
        delay(SETTLE_MS)
        val sheet = attempt("sheet") { load(url) ?: throw IOException("The source gave no picture") }
        if (sheet == null) {
            failures[url] = failed + 1
            return null
        }
        sheets[url] = sheet
        val oldest = sheets.entries.iterator()
        while (sheets.size > 1 && sheets.values.sumOf { sizeOf(it).toLong() } > maxBytes) {
            oldest.next()
            oldest.remove()
        }
        return sheet
    }

    /** The preview is an extra: whatever an extension or its server does wrong ends here, in the log. */
    private suspend fun <T> attempt(what: String, log: Boolean = true, block: suspend () -> T?): T? = try {
        block()
    } catch (e: Exception) {
        // Cancelled by the finger or the player, or only a time limit inside the extension?
        currentCoroutineContext().ensureActive()
        if (log) AnimeLog.w("seek preview: no picture ($what)", e)
        null
    } catch (e: OutOfMemoryError) {
        AnimeLog.w("seek preview: picture too large ($what)", e)
        null
    }

    companion object {
        const val SETTLE_MS = 80L
        const val MAX_ATTEMPTS = 2
        const val MAX_CACHE_BYTES = 32 * 1024 * 1024
    }
}

/** A decoded picture sheet, at 1/[sample] of its size. */
internal class AnimeSeekSheet(val bitmap: Bitmap, val sample: Int)

internal typealias AnimeSeekBitmaps = AnimeSeekPictures<AnimeSeekSheet, ImageBitmap>

/** The pictures [source] has for [video]. A source of an older extensions-lib simply has none. */
internal fun animeSeekPictures(source: AnimeHttpSource, video: Video): AnimeSeekBitmaps = AnimeSeekPictures(
    find = {
        val info = withTimeout(FIND_TIMEOUT_MS) { callAnimeSource { source.getVideoThumbnails(video) } }
        info?.let(::AnimeSeekTiles)
    },
    load = { url ->
        callAnimeSource {
            // A source with its own loader may have to unscramble the picture. The default one can't be cancelled
            // and doesn't send the video's headers, so it is replaced.
            if (classOverridesMethod(source.javaClass, AnimeHttpSource::class.java, "getImageTile")) {
                source.getImageTile(url)?.let { AnimeSeekSheet(it, sample = 1) }
            } else {
                val headers = animeSeekPictureHeaders(video.headers ?: source.headers)
                decodeSheet(source.client.downloadSeekSheet(Request.Builder().url(url).headers(headers).build()))
            }
        }
    },
    crop = ::cropTile,
    sizeOf = { it.bitmap.allocationByteCount },
)

/** Cancelling the coroutine closes the connection, also in the middle of the body. Blocks its (IO) thread. */
internal suspend fun OkHttpClient.downloadSeekSheet(
    request: Request,
): ByteArray = suspendCancellableCoroutine { waiting ->
    val call = newCall(request)
    waiting.invokeOnCancellation { call.cancel() }
    try {
        val bytes = call.execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body.source()
            if (body.request(MAX_DOWNLOAD_BYTES + 1)) throw IOException("The picture is too large")
            body.readByteArray()
        }
        waiting.resume(bytes)
    } catch (e: Exception) {
        waiting.resumeWithException(e)
    }
}

private fun decodeSheet(bytes: ByteArray): AnimeSeekSheet {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) throw IOException("Not a picture")
    options.inSampleSize = animeSeekSample(options.outWidth, options.outHeight)
    options.inJustDecodeBounds = false
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: throw IOException("Broken picture")
    return AnimeSeekSheet(bitmap, options.inSampleSize)
}

/** One tile as a small bitmap of its own, so drawing it never uploads the whole sheet. */
private fun cropTile(sheet: AnimeSeekSheet, tile: TileInfo): ImageBitmap? {
    val crop = animeSeekCrop(tile, sheet.bitmap.width, sheet.bitmap.height, sheet.sample) ?: return null
    val scale = MAX_PICTURE_PIXELS / maxOf(crop.width, crop.height)
    val matrix = if (scale < 1f) Matrix().apply { setScale(scale, scale) } else null
    return Bitmap.createBitmap(sheet.bitmap, crop.x, crop.y, crop.width, crop.height, matrix, true).asImageBitmap()
}

private const val FIND_TIMEOUT_MS = 20_000L
private const val MAX_DOWNLOAD_BYTES = 16L * 1024 * 1024

/** Enough for 160 dp on every screen. */
private const val MAX_PICTURE_PIXELS = 640f
