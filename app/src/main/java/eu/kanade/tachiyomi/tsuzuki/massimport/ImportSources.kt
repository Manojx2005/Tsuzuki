package eu.kanade.tachiyomi.tsuzuki.massimport

import eu.kanade.tachiyomi.jsplugin.source.JsSource
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.tsuzuki.update.awaitSourcesReady
import tachiyomi.domain.source.service.SourceManager

/**
 * The sources a mass import can use, once extensions and JS plugins have loaded. An import that Android starts again
 * in a new process otherwise sees none of them and ends as "completed" without importing anything.
 */
internal suspend fun loadedImportSources(sourceManager: SourceManager): List<CatalogueSource> {
    awaitSourcesReady(sourceManager.isInitialized)
    return sourceManager.getAll().filterIsInstance<CatalogueSource>()
        .filter { it is HttpSource || it is JsSource }
}
