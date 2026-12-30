package eu.kanade.tachiyomi.tsuzuki.search

import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.NovelGlobalSearchScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** The action other apps and extensions send to search novels; `eu.kanade.tachiyomi.SEARCH` searches manga. */
internal const val INTENT_SEARCH_NOVEL = "eu.kanade.tachiyomi.novel.SEARCH"

/**
 * The search another app asked for. [filter] is the package of one extension. Right after the app started the
 * extensions are still loading, so this waits for them: without them the search would be for the wrong kind or empty.
 */
internal suspend fun externalSearchScreen(
    query: String,
    filter: String?,
    novelAction: Boolean,
    extensionManager: ExtensionManager,
    sourceManager: SourceManager = Injekt.get(),
): Screen {
    if (filter == null) return searchScreen(query, null, novelAction)
    withTimeoutOrNull(SOURCES_TIMEOUT_MS) { sourceManager.isInitialized.first { it } }
    val kinds = extensionManager.installedSources(filter).map { it.isNovelSource() }
    val target = externalSearchTarget(filter, kinds, novelAction)
    return searchScreen(query, target.filter, target.novels)
}

internal data class ExternalSearchTarget(val filter: String?, val novels: Boolean)

/**
 * [kinds] says for each source of the extension whether it has novels. An extension with one kind decides; one with
 * both leaves it to the action. A package that is not an extension here matches nothing, so everything is searched.
 */
internal fun externalSearchTarget(filter: String, kinds: List<Boolean>, novelAction: Boolean) = ExternalSearchTarget(
    filter = filter.takeIf { kinds.isNotEmpty() },
    novels = kinds.distinct().singleOrNull() ?: novelAction,
)

private fun searchScreen(query: String, filter: String?, novels: Boolean): Screen =
    if (novels) NovelGlobalSearchScreen(query, filter) else GlobalSearchScreen(query, filter)

private const val SOURCES_TIMEOUT_MS = 15_000L
