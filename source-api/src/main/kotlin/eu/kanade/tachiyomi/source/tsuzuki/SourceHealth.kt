package eu.kanade.tachiyomi.source.tsuzuki

import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.HttpSource
import tachiyomi.core.common.tsuzuki.withSourceHealthRequest

/** Native extensions may build and execute requests directly from their suspend methods. */
suspend fun <T> Source.withSourceHealth(listing: Boolean = false, block: suspend () -> T): T =
    if (this is HttpSource) withSourceHealthRequest(id, listing = listing, block = block) else block()

/** Anime extensions can override suspend methods and issue requests beyond the HTTP base methods. */
suspend fun <T> AnimeSource.withSourceHealth(listing: Boolean = false, block: suspend () -> T): T =
    if (this is AnimeHttpSource) withSourceHealthRequest(id, anime = true, listing, block) else block()
