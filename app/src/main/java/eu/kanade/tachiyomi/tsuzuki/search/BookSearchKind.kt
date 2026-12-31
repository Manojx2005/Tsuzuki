package eu.kanade.tachiyomi.tsuzuki.search

import androidx.lifecycle.viewmodel.CreationExtras

/** What a global search looks for. [ALL] also searches the anime sources. */
enum class BookSearchKind {
    ALL,
    NOVELS,
    MANGA,
    ;

    /** [hideManga] is the setting that takes manga out of the app; it counts for [ALL] too. */
    fun includes(novelSource: Boolean, hideManga: Boolean): Boolean = when (this) {
        ALL -> novelSource || !hideManga
        NOVELS -> novelSource
        MANGA -> !novelSource
    }
}

/** Opens the search on novels, manga and anime together. */
internal val SEARCH_ALL_KEY = CreationExtras.Key<Boolean>()
