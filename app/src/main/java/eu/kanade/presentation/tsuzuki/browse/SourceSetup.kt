package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.jsplugin.JsPluginManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.tsuzuki.anime.local.LocalAnimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import mihon.domain.extension.interactor.GetExtensionStores
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.LocalNovelSource
import tachiyomi.source.local.LocalSource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

internal enum class SourceSetupStage { ADD_LIST, CHOOSE_SOURCES, READY }

internal fun sourceSetupStage(listCount: Int, hasOnlineSources: Boolean): SourceSetupStage = when {
    hasOnlineSources -> SourceSetupStage.READY
    listCount > 0 -> SourceSetupStage.CHOOSE_SOURCES
    else -> SourceSetupStage.ADD_LIST
}

internal data class SourceSetup(val listCount: Int, val hasOnlineSources: Boolean) {
    val stage get() = sourceSetupStage(listCount, hasOnlineSources)
}

@Composable
internal fun rememberSourceSetup(animeEnabled: Boolean): Map<BrowseMedia, SourceSetup>? {
    val reading by remember {
        val sources = Injekt.get<SourceManager>()
        val preferences = Injekt.get<SourcePreferences>()
        combine(
            Injekt.get<GetExtensionStores>().subscribe(),
            Injekt.get<JsPluginManager>().repositories,
            sources.sources,
            sources.isInitialized,
            preferences.disabledExtensionRepos.changes(),
        ) { stores, js, installed, initialized, disabledRepos ->
            if (!initialized) return@combine null
            val online = installed.filterIsInstance<CatalogueSource>()
                .filterNot { it.id == LocalSource.ID || it.id == LocalNovelSource.ID }
            val enabledStores = stores.filterNot { it.indexUrl in disabledRepos }
            mapOf(
                BrowseMedia.NOVELS to SourceSetup(
                    enabledStores.count { it.isNovel } + js.count { it.enabled },
                    online.any { it.isNovelSource() },
                ),
                BrowseMedia.MANGA to SourceSetup(
                    enabledStores.count { !it.isNovel },
                    online.any { !it.isNovelSource() },
                ),
            )
        }.flowOn(Dispatchers.IO)
    }.collectAsState(null)
    if (!animeEnabled) return reading
    val animeRepos by rememberAnimeBrowseRepos()
    val animeSources by rememberAnimeBrowseSources()
    return reading?.plus(
        BrowseMedia.ANIME to
            SourceSetup(animeRepos.size, animeSources.any { it.source.id != LocalAnimeSource.LOCAL_ANIME_SOURCE_ID }),
    )
}
