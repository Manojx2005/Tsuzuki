package eu.kanade.tachiyomi.tsuzuki.anime

import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.category.anime.model.AnimeCategory
import tachiyomi.domain.items.episode.model.Episode
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Aniyomi parity (owner 2026-11-28): "Download ahead" — while watching a downloaded episode whose next episode is
 * downloaded too, past [ANIME_DOWNLOAD_AHEAD_FRACTION] of it, queue the next N unseen episodes. 0 = off.
 */
internal fun animeDownloadAhead(preferences: PreferenceStore) =
    preferences.getInt("tsuzuki_anime_download_ahead", 0)

/** The choices Aniyomi offers (0 = off). */
internal val ANIME_DOWNLOAD_AHEAD_CHOICES = listOf(0, 2, 3, 5, 10)

/** Aniyomi checks at 35 % of the episode. */
internal const val ANIME_DOWNLOAD_AHEAD_FRACTION = 0.35

/**
 * Aniyomi parity: when an episode becomes seen, other unseen episodes with the same number (another release group's
 * copy, a re-upload) are marked seen too. Off by default, as in Aniyomi.
 */
internal fun animeMarkDuplicatesSeen(preferences: PreferenceStore) =
    preferences.getBoolean("tsuzuki_anime_mark_duplicates_seen", false)

/**
 * The episodes to queue ahead of [currentId] in [ordered] (playback order): only when the current and the next
 * episode are both [saved] (so streaming viewers never download unasked), then the next [amount] unseen episodes
 * after the next one that are not already in the queue ([inQueue]).
 */
internal fun animeEpisodesToDownloadAhead(
    ordered: List<Episode>,
    currentId: Long,
    saved: Set<Long>,
    inQueue: Set<Long>,
    amount: Int,
): List<Episode> {
    if (amount <= 0) return emptyList()
    val index = ordered.indexOfFirst { it.id == currentId }
    val next = ordered.getOrNull(index + 1) ?: return emptyList()
    if (index < 0 || currentId !in saved || next.id !in saved) return emptyList()
    return ordered.drop(index + 2).filter { !it.seen && it.id !in inQueue }.take(amount)
}

/** Unseen episodes that share [seen]'s recognised number (a negative number is "unknown" and never matches). */
internal fun animeDuplicateEpisodes(episodes: List<Episode>, seen: Episode): Set<Long> =
    if (seen.episodeNumber < 0) {
        emptySet()
    } else {
        episodes.filter { !it.seen && it.id != seen.id && it.episodeNumber == seen.episodeNumber }
            .mapTo(hashSetOf()) { it.id }
    }

/** Aniyomi parity: queue episodes a refresh finds for a show in the library. Off by default. */
internal fun animeDownloadNewEpisodes(preferences: PreferenceStore) =
    preferences.getBoolean("tsuzuki_anime_download_new", false)

/**
 * What to queue after a refresh of a show that had the episodes [knownIds]: the added ones that are unseen, are not
 * from a hidden release group, and do not repeat an episode number already watched.
 */
internal fun newAnimeEpisodesToDownload(
    after: List<Episode>,
    knownIds: Set<Long>,
    excludedGroups: Set<String>,
): List<Episode> {
    val watched = after.filter { it.seen && it.episodeNumber >= 0 }.mapTo(hashSetOf(), Episode::episodeNumber)
    return after.filter { it.id !in knownIds && !it.seen && it.episodeNumber !in watched }
        .filterAnimeGroups(excludedGroups)
        .sortedWith(animeEpisodeNumberOrder)
}

/**
 * The anime counterparts of the book library's per-category settings. Shelves are stored as id strings, as book
 * categories are; the default shelf has id 0.
 */
internal class AnimeShelfRulePreferences(store: PreferenceStore) {
    val updateIncluded = store.getStringSet("tsuzuki_anime_update_shelves")
    val updateExcluded = store.getStringSet("tsuzuki_anime_update_shelves_exclude")
    val downloadNewIncluded = store.getStringSet("tsuzuki_anime_download_new_shelves")
    val downloadNewExcluded = store.getStringSet("tsuzuki_anime_download_new_shelves_exclude")
    val deleteExcluded = store.getStringSet("tsuzuki_anime_delete_exclude_shelves")
    val deleteBookmarked = store.getBoolean("tsuzuki_anime_delete_bookmarked", false)
    val defaultShelf = store.getInt("tsuzuki_anime_default_shelf", ASK_FOR_SHELF)

    val shelfSets = listOf(updateIncluded, updateExcluded, downloadNewIncluded, downloadNewExcluded, deleteExcluded)

    /** Drops a deleted shelf from every setting, as deleting a book category does. */
    fun forgetShelf(id: Long) {
        shelfSets.forEach { preference -> preference.getAndSet { it - id.toString() } }
        if (defaultShelf.get().toLong() == id) defaultShelf.delete()
    }

    companion object {
        const val ASK_FOR_SHELF = -1
    }
}

/**
 * The book library's include / exclude rule: a show passes when it is on an included shelf (or none is chosen) and on
 * no excluded one. A show on no shelf counts as on the default shelf. Rules for shelves missing from [existing] are
 * ignored, so a shelf that is gone can never stop every update.
 */
internal fun animeShelfAllowed(
    shelfIds: Set<Long>,
    included: Set<String>,
    excluded: Set<String>,
    existing: Set<Long>,
): Boolean {
    val known = existing + DEFAULT_SHELF
    val include = included.mapNotNullTo(hashSetOf<Long>()) { id -> id.toLongOrNull()?.takeIf { it in known } }
    val exclude = excluded.mapNotNullTo(hashSetOf<Long>()) { id -> id.toLongOrNull()?.takeIf { it in known } }
    return matchesShelfSelection(shelfIds, include) { it in exclude }
}

/**
 * Where a newly added show goes, or null to ask, by the book library's default category rule: the chosen shelf while
 * it exists; the default shelf when that is chosen or there is no other shelf.
 */
internal fun defaultAnimeShelves(defaultShelf: Int, shelves: List<AnimeCategory>): Set<Long>? {
    val chosen = defaultShelf.toLong()
    return when {
        shelves.any { !it.isSystem && it.id == chosen } -> setOf(chosen)
        chosen == DEFAULT_SHELF || shelves.all(AnimeCategory::isSystem) -> setOf(DEFAULT_SHELF)
        else -> null
    }
}

/** [defaultAnimeShelves] with the saved setting: the shelves to add a show to at once, or null to show the picker. */
internal suspend fun defaultAnimeShelves(library: AnimeLibraryStore): Set<Long>? =
    defaultAnimeShelves(AnimeShelfRulePreferences(Injekt.get()).defaultShelf.get(), library.getShelves())

/**
 * Whether "Delete anime episodes after watching" may remove an episode: never a bookmarked one unless that is
 * allowed, and never one of a show on an excluded shelf (the book library's two limits).
 */
internal fun animeMayDeleteAfterWatched(
    bookmarked: Boolean,
    shelfIds: Set<Long>,
    deleteBookmarked: Boolean,
    excludedShelves: Set<String>,
): Boolean = (!bookmarked || deleteBookmarked) &&
    matchesShelfSelection(shelfIds) { it.toString() in excludedShelves }

/** [animeMayDeleteAfterWatched] for [episode] with the saved settings. */
internal suspend fun animeMayDeleteAfterWatched(library: AnimeLibraryStore, episode: Episode): Boolean {
    val rules = AnimeShelfRulePreferences(Injekt.get())
    return animeMayDeleteAfterWatched(
        bookmarked = episode.bookmark,
        shelfIds = library.shelfIds(episode.animeId),
        deleteBookmarked = rules.deleteBookmarked.get(),
        excludedShelves = rules.deleteExcluded.get(),
    )
}

private inline fun matchesShelfSelection(
    shelfIds: Set<Long>,
    included: Set<Long> = emptySet(),
    isExcluded: (Long) -> Boolean,
): Boolean {
    val shelves = shelfIds.ifEmpty { setOf(DEFAULT_SHELF) }
    return (included.isEmpty() || shelves.any { it in included }) && shelves.none(isExcluded)
}

private const val DEFAULT_SHELF = 0L
