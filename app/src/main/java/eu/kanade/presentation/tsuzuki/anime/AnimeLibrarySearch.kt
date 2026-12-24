package eu.kanade.presentation.tsuzuki.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager
import eu.kanade.tachiyomi.ui.library.LibrarySearchSpec
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.repository.AnimeSourceRepository
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * The book library's search rules for an anime: comma-separated terms that must all match, `-` leaves a term out, and
 * the `title:` / `author:` / `tag:` / `source:`... prefixes. A term matches the title, other titles, author, artist,
 * description, a genre or the source's name. A lone `-` (one still being typed) is ignored.
 */
internal fun matchesAnimeSearch(
    anime: Anime,
    spec: LibrarySearchSpec,
    sourceName: String = "",
    alternativeTitles: Boolean = true,
): Boolean {
    fun matches(text: String?, term: String, regex: Regex?): Boolean =
        text != null && (regex?.containsMatchIn(text) ?: text.contains(term, ignoreCase = true))

    fun matchesField(text: String?) = matches(text, spec.term, spec.termRegex)

    return when (spec.field) {
        LibrarySearchSpec.Field.ID -> anime.id == spec.term.toLongOrNull()
        LibrarySearchSpec.Field.TITLE -> matchesField(anime.title)
        LibrarySearchSpec.Field.AUTHOR -> matchesField(anime.author)
        LibrarySearchSpec.Field.ARTIST -> matchesField(anime.artist)
        LibrarySearchSpec.Field.DESCRIPTION -> matchesField(anime.description)
        LibrarySearchSpec.Field.TAG -> anime.genre.orEmpty().any { matchesField(it) }
        LibrarySearchSpec.Field.SOURCE -> matchesField(sourceName)
        LibrarySearchSpec.Field.URL -> matchesField(anime.url)
        // Chapter names are a book search only.
        LibrarySearchSpec.Field.CHAPTER -> false
        LibrarySearchSpec.Field.DEFAULT -> {
            val texts = buildList<String?> {
                add(anime.title)
                if (alternativeTitles) addAll(anime.alternativeTitles.orEmpty())
                add(anime.author)
                add(anime.artist)
                add(anime.description)
                addAll(anime.genre.orEmpty())
                add(sourceName)
                if (spec.searchByUrl) add(anime.url)
            }
            spec.subTerms.filter { it.text.isNotEmpty() }.all { sub ->
                texts.any { matches(it, sub.text, sub.regex) } != sub.negate
            }
        }
    }
}

/** [matchesAnimeSearch] for the typed [query] with the book library's search settings; null while nothing is typed. */
@Composable
internal fun rememberAnimeSearch(query: String, preferences: LibraryPreferences): ((Anime) -> Boolean)? {
    val useRegex by preferences.useRegexSearch.collectAsState()
    val searchByUrl by preferences.searchByUrl.collectAsState()
    val alternativeTitles by preferences.searchAlternativeTitles.collectAsState()
    val sourceNames = rememberAnimeSourceNames()
    return remember(query, useRegex, searchByUrl, alternativeTitles, sourceNames) {
        if (query.isEmpty()) {
            null
        } else {
            val spec = LibrarySearchSpec.parse(query, useRegex, searchByUrl)
            val matches: (Anime) -> Boolean = {
                matchesAnimeSearch(it, spec, sourceNames[it.source].orEmpty(), alternativeTitles)
            }
            matches
        }
    }
}

/** Source names by id, uninstalled sources included. Read again when the anime extensions change. */
@Composable
private fun rememberAnimeSourceNames(): Map<Long, String> {
    val changes by remember { AnimeSourceManager.extensionChanges }.collectAsState()
    val names by produceState(emptyMap<Long, String>(), changes) {
        value = Injekt.get<AnimeSourceRepository>().awaitAll().associate { it.id to it.name }
    }
    return names
}
