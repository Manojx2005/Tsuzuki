package eu.kanade.tachiyomi.tsuzuki.anime.player

import eu.kanade.tachiyomi.animesource.model.ThumbnailInfo
import eu.kanade.tachiyomi.animesource.model.TileInfo
import okhttp3.Headers

/**
 * P3.7: the pictures a source offers for one video (`AnimeHttpSource.getVideoThumbnails`), in time order. Extensions
 * fill this in, so tiles that can't be used (no such sheet, a negative place or time, no size) are left out here.
 */
internal class AnimeSeekTiles(info: ThumbnailInfo) {
    private val urls = info.imageTileUrls.toList()
    private val tiles = info.tileInfo
        .filter {
            !urls.getOrNull(it.imageIndex).isNullOrBlank() &&
                it.timeMs >= 0 && it.x >= 0 && it.y >= 0 && it.width > 0 && it.height > 0
        }
        .sortedBy { it.timeMs }

    val isEmpty: Boolean get() = tiles.isEmpty()

    /** How many tiles were left out. */
    val dropped: Int = info.tileInfo.size - tiles.size

    /** The picture showing at [seconds]: the last one that starts at or before it. */
    fun at(seconds: Double): TileInfo? {
        if (!seconds.isFinite()) return null
        val ms = (seconds * 1_000).toLong()
        // Never "found", so this is always -(how many tiles start by then) - 1.
        val result = tiles.binarySearch { if (it.timeMs <= ms) -1 else 1 }
        return tiles.getOrNull(-result - 2)
    }

    fun url(tile: TileInfo): String = urls[tile.imageIndex]
}

/** A rectangle in the pixels of a decoded sheet. */
internal data class AnimeSeekCrop(val x: Int, val y: Int, val width: Int, val height: Int)

/**
 * Where [tile] is in a sheet decoded to [sheetWidth] x [sheetHeight] at 1/[sample] of its size. Sheets are sometimes
 * a few pixels short, so an edge tile is cut to the sheet; null when less than half of it is there.
 */
internal fun animeSeekCrop(tile: TileInfo, sheetWidth: Int, sheetHeight: Int, sample: Int = 1): AnimeSeekCrop? {
    fun span(start: Int, length: Int, limit: Int): IntRange? {
        val from = start / sample
        val to = (start.toLong() + length) / sample
        val end = minOf(to, limit.toLong())
        return if (end <= from || (end - from) * 2 < to - from) null else from until end.toInt()
    }
    val across = span(tile.x, tile.width, sheetWidth) ?: return null
    val down = span(tile.y, tile.height, sheetHeight) ?: return null
    return AnimeSeekCrop(across.first, down.first, across.last - across.first + 1, down.last - down.first + 1)
}

/** `BitmapFactory`'s `inSampleSize` that keeps a decoded sheet within [maxPixels]. */
internal fun animeSeekSample(width: Int, height: Int, maxPixels: Long = ANIME_SEEK_MAX_SHEET_PIXELS): Int {
    var sample = 1
    while ((width.toLong() / sample) * (height / sample) > maxPixels) sample *= 2
    return sample
}

/** The video's own headers, without the ones that only describe the video request. */
internal fun animeSeekPictureHeaders(video: Headers): Headers = video.newBuilder().apply {
    listOf("Range", "If-Range", "Host", "Accept-Encoding", "Content-Length", "Content-Type").forEach(::removeAll)
}.build()

/** Whether [type] or a parent below [stopAt] declares [method]. */
internal fun classOverridesMethod(type: Class<*>, stopAt: Class<*>, method: String): Boolean =
    generateSequence<Class<*>>(type) { it.superclass }
        .takeWhile { it != stopAt }
        .any { parent -> parent.declaredMethods.any { it.name == method } }

/** The middle of the preview: over the thumb, which runs from the right in right-to-left layouts. */
internal fun animeSeekCentre(fraction: Float, barLeft: Float, barWidth: Float, rtl: Boolean): Float {
    val shown = fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    return barLeft + barWidth * if (rtl) 1f - shown else shown
}

/** The left side of a [width] wide preview around [centre], kept between [from] and [to]; centred if it can't fit. */
internal fun animeSeekLeft(centre: Float, width: Int, from: Int, to: Int): Int = if (width >= to - from) {
    from + (to - from - width) / 2
} else {
    (centre - width / 2f).toInt().coerceIn(from, to - width)
}

/** 32 MB decoded; more than the usual 10 x 10 sheet of 320 x 180 pictures. */
internal const val ANIME_SEEK_MAX_SHEET_PIXELS = 8_000_000L
