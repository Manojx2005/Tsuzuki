package eu.kanade.tachiyomi.tsuzuki.update

import eu.kanade.tachiyomi.jsplugin.model.JsPlugin

/** The [known] plugins of the repositories that gave no answer: a failed refresh is not an empty repository. */
internal fun pluginsOfFailedRepositories(known: List<JsPlugin>, failedUrls: Set<String>): List<JsPlugin> =
    known.filter { it.repositoryUrl in failedUrls }
