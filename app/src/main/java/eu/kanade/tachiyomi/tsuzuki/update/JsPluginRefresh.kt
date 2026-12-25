package eu.kanade.tachiyomi.tsuzuki.update

import eu.kanade.tachiyomi.jsplugin.model.JsPlugin
import eu.kanade.tachiyomi.jsplugin.model.JsPluginRepository

/** The [known] plugins of the repositories that gave no answer: a failed refresh is not an empty repository. */
internal fun pluginsOfFailedRepositories(known: List<JsPlugin>, failedUrls: Set<String>): List<JsPlugin> =
    known.filter { it.repositoryUrl in failedUrls }

/**
 * Whether the [known] list can be shown without asking the [repositories] again: every one that is on has given
 * plugins, and none of the plugins comes from one that was switched off or removed.
 */
internal fun isPluginListComplete(known: List<JsPlugin>, repositories: List<JsPluginRepository>): Boolean =
    known.isNotEmpty() &&
        known.mapNotNullTo(mutableSetOf()) { it.repositoryUrl } ==
        repositories.filter { it.enabled }.mapTo(mutableSetOf()) { it.url }
