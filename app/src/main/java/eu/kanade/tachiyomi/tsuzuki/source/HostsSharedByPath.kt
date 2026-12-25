package eu.kanade.tachiyomi.tsuzuki.source

import java.net.URI

/**
 * The hosts among [baseUrls] whose source covers only a part of the site, such as `site.com/fr`. There the host alone
 * doesn't tell which source a link belongs to.
 */
internal fun hostsWithPath(baseUrls: List<String>): Set<String> = baseUrls.mapNotNullTo(HashSet()) { base ->
    val uri = runCatching { URI(if (base.startsWith("http")) base else "https://$base") }.getOrNull()
    uri?.takeUnless { it.path.orEmpty().trimEnd('/').isEmpty() }?.host?.lowercase()?.removePrefix("www.")
}

/** Whether links on [host] can belong to different sources, given the [hostsWithPath] of all sources. */
internal fun isSharedByPath(host: String, hostsWithPath: Set<String>): Boolean =
    hostsWithPath.any { host == it || host.endsWith(".$it") || it.endsWith(".$host") }
