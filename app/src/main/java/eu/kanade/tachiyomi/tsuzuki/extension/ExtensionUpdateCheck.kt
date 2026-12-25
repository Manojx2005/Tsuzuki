package eu.kanade.tachiyomi.tsuzuki.extension

import mihon.domain.extension.repository.ExtensionCatalogues

/** Whether a store answered. A check without any answer, such as offline, must not block the next one for a day. */
internal fun ExtensionCatalogues.countsAsCheck(): Boolean = extensions.isNotEmpty() || failedIndexUrls.isEmpty()
