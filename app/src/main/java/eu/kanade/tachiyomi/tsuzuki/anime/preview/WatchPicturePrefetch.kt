package eu.kanade.tachiyomi.tsuzuki.anime.preview

import android.content.Context
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Scale
import eu.kanade.presentation.tsuzuki.anime.AnimeWatchContent
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeCustomCover
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.ceil

/**
 * Decodes the pictures at the top of Home › Watch ahead of time, so they are not faded in after the page (N31). Only
 * what is already on the device: the captured frame of the resume card and covers from the disk cache.
 */
internal fun prefetchWatchPictures(context: Context, content: AnimeWatchContent) {
    val metrics = context.resources.displayMetrics
    val loader = context.imageLoader

    fun cover(animeId: Long, fallback: String?) =
        AnimeCustomCover.url(context, animeId, AnimeCustomCover.preference(animeId).get()) ?: fallback

    fun prefetch(data: Any, width: Int, height: Int) {
        loader.enqueue(
            ImageRequest.Builder(context).data(data).size(width, height)
                // As the cropped pictures on the page ask for it, or the decoded one would be too small to be used.
                .scale(Scale.FILL).networkCachePolicy(CachePolicy.DISABLED).build(),
        )
    }

    content.hero?.let { (anime, episode) ->
        val frames = Injekt.get<AnimeFrameStore>()
        val version = frames.versions.value[episode.id] ?: 0
        if (version > 0) {
            val width = metrics.widthPixels
            val preview = AnimeEpisodePreview(
                animeId = episode.animeId,
                episodeId = episode.id,
                previewUrl = episode.previewUrl,
                coverUrl = cover(anime.id, anime.thumbnailUrl),
                frameVersion = version,
                sourceId = anime.source,
                // Part of the cache key, so it has to be what the card uses. The saved frame is read first.
                networkAllowed = previewNetworkAllowed(frames.mode.get(), frames.network.value.isWifi),
            )
            prefetch(preview, width, width * 9 / 16)
        }
    }
    val coverWidth = ceil(108 * metrics.density).toInt()
    content.entries.take(metrics.widthPixels / coverWidth + 1).forEach { (anime) ->
        cover(anime.id, anime.thumbnailUrl)?.let { prefetch(it, coverWidth, ceil(coverWidth * 1.5f).toInt()) }
    }
}
