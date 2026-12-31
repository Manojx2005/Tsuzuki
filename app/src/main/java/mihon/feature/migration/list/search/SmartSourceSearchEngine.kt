package mihon.feature.migration.list.search

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.tsuzuki.withSourceHealth
import mihon.domain.manga.model.toDomainManga
import tachiyomi.domain.manga.model.Manga

class SmartSourceSearchEngine(extraSearchParams: String?) : BaseSmartSearchEngine<SManga>(extraSearchParams) {

    override fun getTitle(result: SManga) = result.title

    suspend fun regularSearch(source: Source, manga: Manga): Manga? {
        return regularSearch(makeSearchAction(source), manga.allTitles()).let {
            it?.toDomainManga(source.id, source.isNovelSource())
        }
    }

    suspend fun deepSearch(source: Source, manga: Manga): Manga? {
        return deepSearch(makeSearchAction(source), manga.allTitles()).let {
            it?.toDomainManga(source.id, source.isNovelSource())
        }
    }

    private fun Manga.allTitles() = (listOf(title) + alternativeTitles.filter(String::isNotBlank)).distinct()

    private fun makeSearchAction(source: Source): SearchAction<SManga> = { query ->
        source.withSourceHealth(listing = true) { source.getSearchManga(1, query, source.getFilterList()).mangas }
    }
}
