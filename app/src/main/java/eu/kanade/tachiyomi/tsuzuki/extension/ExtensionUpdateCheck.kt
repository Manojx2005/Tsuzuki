package eu.kanade.tachiyomi.tsuzuki.extension

import eu.kanade.tachiyomi.extension.model.Extension
import mihon.domain.extension.repository.ExtensionCatalogues

/** Whether a store answered. A check without any answer, such as offline, must not block the next one for a day. */
internal fun ExtensionCatalogues.countsAsCheck(): Boolean = extensions.isNotEmpty() || failedIndexUrls.isEmpty()

/**
 * The newest entry for this extension in the stores whose key it is signed with. Android refuses to replace it with an
 * apk of any other store, so an update from there would fail every time.
 */
internal fun Extension.Installed.findListing(available: Collection<Extension.Available>): Extension.Available? =
    available
        .filter { it.pkgName == pkgName && (signatures.isEmpty() || it.store.signingKey in signatures) }
        .maxWithOrNull(compareBy<Extension.Available> { it.versionCode }.thenBy { it.libVersion })

internal fun Extension.Installed.findUpdate(available: Collection<Extension.Available>): Extension.Available? =
    findListing(available)?.takeIf { it.versionCode > versionCode || it.libVersion > libVersion }
