package eu.kanade.tachiyomi.tsuzuki.anime

import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import kotlinx.coroutines.CancellationException
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.editedAnimeTitle
import tachiyomi.domain.items.episode.model.Episode
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Runs [refresh] for [show] and queues the episodes it added when "Download new anime episodes" is on. The first fetch
 * of a show queues nothing: every episode is new then. Shows on shelves the setting leaves out queue nothing either.
 * A failure to queue never fails the refresh.
 */
internal suspend fun <T> refreshAndDownloadNew(
    library: AnimeLibraryStore,
    show: Anime?,
    sourceName: String,
    refresh: suspend () -> T,
): T {
    val enabled = show != null && show.favorite && animeDownloadNewEpisodes(Injekt.get<PreferenceStore>()).get() &&
        onDownloadNewShelf(library, show.id)
    val known = if (enabled) library.getEpisodes(show.id).mapTo(hashSetOf(), Episode::id) else emptySet()
    val result = refresh()
    if (!enabled || known.isEmpty()) return result
    try {
        val found = newAnimeEpisodesToDownload(library.getEpisodes(show.id), known, show.memo.excludedAnimeGroups())
        if (found.isNotEmpty()) {
            AnimeLog.i("download new: ${found.size} episode(s) of anime ${show.id}")
            Injekt.get<AnimeDownloads>()
                .enqueueAndAwait(show.source, sourceName, show.memo.editedAnimeTitle(show.title), found)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AnimeLog.w("could not queue new episodes", e)
    }
    return result
}

private suspend fun onDownloadNewShelf(library: AnimeLibraryStore, animeId: Long): Boolean {
    val rules = AnimeShelfRulePreferences(Injekt.get())
    val included = rules.downloadNewIncluded.get()
    val excluded = rules.downloadNewExcluded.get()
    if (included.isEmpty() && excluded.isEmpty()) return true
    val existing = library.getShelves().mapTo(hashSetOf()) { it.id }
    return animeShelfAllowed(library.shelfIds(animeId), included, excluded, existing)
}
