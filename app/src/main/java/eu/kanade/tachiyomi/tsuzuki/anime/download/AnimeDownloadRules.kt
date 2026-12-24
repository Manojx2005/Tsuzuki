package eu.kanade.tachiyomi.tsuzuki.anime.download

import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeHosterEntry
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeHosterState
import kotlinx.serialization.Serializable
import tachiyomi.domain.items.episode.model.Episode
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The free space a download needs to start, as for books (Downloader.MIN_DISK_SPACE). */
internal const val ANIME_MIN_FREE_BYTES = 200L * 1024 * 1024

internal class AnimeDownloadLowSpace : IOException("Not enough free space for an episode")

/** [available] is negative when Android could not say; books download then too. */
internal fun animeSpaceIsLow(available: Long): Boolean = available in 0 until ANIME_MIN_FREE_BYTES

/**
 * How long to wait before trying a failed episode again, or null to give up. Three more tries after 2, 4 and 8
 * seconds, as Aniyomi's and the books' downloaders do. A format that can't be saved and a full disk stay failed.
 */
internal fun animeDownloadRetryDelay(failures: Int, error: Throwable): Duration? = when {
    error is UnsupportedAnimeDownload || error is AnimeDownloadLowSpace -> null
    failures in 1..MAX_RETRIES -> (1 shl failures).seconds
    else -> null
}

/** The server and video picked in an episode's options, found again by name when its download starts. */
@Serializable
internal data class AnimeVideoChoice(val server: String, val video: String)

/**
 * [ordered] with the [choice] first: that video on that server, then the server's other videos. The rest keeps its
 * order as the fallback, so a server that is gone does not fail the episode.
 */
internal fun animeVideosWithChoice(
    ordered: List<Video>,
    hosters: List<AnimeHosterEntry>,
    choice: AnimeVideoChoice?,
): List<Video> {
    if (choice == null) return ordered
    val server = hosters.filter { it.hoster.hosterName == choice.server }
        .flatMap { (it.state as? AnimeHosterState.Ready)?.videos.orEmpty() }
    return ordered.sortedBy { video ->
        when {
            server.none { it === video } -> 2
            video.videoTitle != choice.video -> 1
            else -> 0
        }
    }
}

/** What the details page's Save sheet offers, as the book download sheet does. */
internal enum class AnimeSaveOption(val amount: Int? = null) {
    NEXT_1(1),
    NEXT_5(5),
    NEXT_10(10),
    NEXT_25(25),
    UNWATCHED,
    BOOKMARKED,
    ALL,
}

/**
 * The episodes [option] saves from [ordered] (number order). "Next" and "Unwatched" take one release of each
 * episode number and skip a number that is watched, saved or waiting in any release; failed ones are tried again.
 */
internal fun animeEpisodesToSave(
    option: AnimeSaveOption,
    ordered: List<Episode>,
    statuses: Map<Long, AnimeDownloadStatus>,
): List<Episode> {
    fun Episode.canSave() = statuses[id].let { it == null || it == AnimeDownloadStatus.Failed }
    return when (option) {
        AnimeSaveOption.ALL -> ordered.filter { it.canSave() }
        AnimeSaveOption.BOOKMARKED -> ordered.filter { it.bookmark && it.canSave() }
        else -> {
            val done = ordered.filter { it.seen || !it.canSave() }.mapNotNullTo(hashSetOf()) { it.knownNumber() }
            ordered.asSequence()
                .filter { !it.seen && it.canSave() }
                .filter { episode -> episode.knownNumber()?.let(done::add) ?: true }
                .take(option.amount ?: Int.MAX_VALUE)
                .toList()
        }
    }
}

private fun Episode.knownNumber(): Double? = episodeNumber.takeIf { it.isFinite() && it >= 0 }

private const val MAX_RETRIES = 3
