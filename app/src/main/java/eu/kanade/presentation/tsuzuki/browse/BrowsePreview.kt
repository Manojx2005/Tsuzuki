package eu.kanade.presentation.tsuzuki.browse

import androidx.lifecycle.ViewModel
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.source.tsuzuki.withSourceHealth
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import mihon.domain.manga.model.toDomainManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

internal data class BrowseCatalogue(
    val id: Long,
    val name: String,
    val pinned: Boolean,
    val local: Boolean,
    val book: CatalogueSource? = null,
    val anime: AnimeCatalogueSource? = null,
    val model: Source? = null,
) {
    val supportsLatest get() = book?.supportsLatest ?: anime?.supportsLatest ?: false
}

internal fun uniqueBrowseSources(sources: List<Source>): List<Source> {
    val pinned = sources.filter { Pin.Actual in it.pin }.associateBy { it.id }
    return sources.distinctBy { it.id }.map { pinned[it.id] ?: it }
}

internal fun browseChipSources(
    sources: List<BrowseCatalogue>,
    lastSource: Long?,
    selectedSource: Long?,
): List<BrowseCatalogue> {
    val remote = sources.filterNot { it.local }
    val ordered = (
        remote.filter { it.pinned } +
            listOfNotNull(remote.find { it.id == lastSource }, remote.find { it.id == selectedSource }) +
            remote
        ).distinctBy { it.id }
    val first = ordered.take(10)
    val selected = remote.find { it.id == selectedSource }
    return if (selected != null && selected !in first) first.take(9) + selected else first
}

internal data class PreviewKey(val media: BrowseMedia, val sourceId: Long, val latest: Boolean)
internal data class CatalogueItem(val id: Long, val title: String, val cover: Any?, val favorite: Boolean)
internal data class CataloguePage(val items: List<CatalogueItem>, val nextPage: Int?)
internal data class CataloguePreview(
    val page: CataloguePage? = null,
    val error: Exception? = null,
    val loading: Boolean = false,
)

/** Only the active preview calls load. A page remains available when its chip is revisited. */
internal class BrowsePreviewCache {
    private val mutable = MutableStateFlow<Map<PreviewKey, CataloguePreview>>(emptyMap())
    val entries = mutable.asStateFlow()

    suspend fun load(
        key: PreviewKey,
        downloadedOnly: () -> Boolean,
        next: Boolean = false,
        retry: Boolean = false,
        request: suspend (Int) -> CataloguePage,
    ) {
        lateinit var previous: CataloguePreview
        var pageNumber: Int
        do {
            val snapshot = mutable.value
            previous = snapshot[key] ?: CataloguePreview()
            if (downloadedOnly() || previous.loading) return
            pageNumber = if (next) previous.page?.nextPage ?: return else 1
            if (!next && !retry && (previous.page != null || previous.error != null)) return
        } while (!mutable.compareAndSet(snapshot, snapshot + (key to previous.copy(loading = true, error = null))))
        try {
            if (downloadedOnly()) return
            val page = request(pageNumber)
            val previousItems = if (next) previous.page?.items.orEmpty() else emptyList()
            val combined = (previousItems + page.items).distinctBy { it.id }
            val saved = if (next && combined.size == previousItems.size) page.copy(nextPage = null) else page
            mutable.update { it + (key to CataloguePreview(saved.copy(items = combined))) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mutable.update { it + (key to previous.copy(loading = false, error = e)) }
        } finally {
            mutable.update { entries ->
                val current = entries[key]
                if (current?.loading == true) entries + (key to previous) else entries
            }
        }
    }
}

internal class BrowsePreviewViewModel : ViewModel() {
    val cache = BrowsePreviewCache()

    suspend fun load(key: PreviewKey, source: BrowseCatalogue, next: Boolean, retry: Boolean) {
        val pref = Injekt.get<BasePreferences>().downloadedOnly
        withContext(Dispatchers.IO) {
            cache.load(key, pref::get, next, retry) { page ->
                check(!pref.get()) { "Downloaded only" }
                val book = source.book
                val anime = source.anime
                when {
                    book != null -> {
                        val result = book.withSourceHealth {
                            if (key.latest) book.getLatestUpdates(page) else book.getPopularManga(page)
                        }
                        val mangas = Injekt.get<NetworkToLocalManga>()(
                            result.mangas.distinctBy { it.url }.map { it.toDomainManga(book.id, book.isNovelSource()) },
                        )
                        CataloguePage(
                            mangas.map { CatalogueItem(it.id, it.title, it.asMangaCover(), it.favorite) },
                            (page + 1).takeIf { result.hasNextPage },
                        )
                    }
                    anime != null -> {
                        val result = anime.withSourceHealth {
                            if (key.latest) anime.getLatestUpdates(page) else anime.getPopularAnime(page)
                        }
                        val library = Injekt.get<AnimeLibraryStore>()
                        val items = result.animes.distinctBy { it.url }.map { item ->
                            val existing = library.getAnime(anime.id, item.url)
                            val id = existing?.id ?: library.cacheSearchResult(anime.id, item)
                            CatalogueItem(id, item.title, item.thumbnail_url, existing?.favorite == true)
                        }
                        CataloguePage(items, (page + 1).takeIf { result.hasNextPage })
                    }
                    else -> CataloguePage(emptyList(), null)
                }
            }
        }
    }
}
