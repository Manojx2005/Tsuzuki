package eu.kanade.tachiyomi.ui.download

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

internal fun selectedDownloadQueueTab(requested: Int, animeEnabled: Boolean): Int =
    requested.coerceIn(0, if (animeEnabled) 3 else 2)

internal fun downloadQueueRunning(animeSelected: Boolean, animePaused: Boolean?, sharedRunning: Boolean): Boolean =
    if (animeSelected) animePaused == false else sharedRunning

/** The pause or resume button reflects the whole download queue, even when a filter hides some rows. */
internal fun showDownloadQueueControl(
    selectedTab: Int,
    hasManga: Boolean,
    hasNovels: Boolean,
    animeHasQueued: Boolean,
): Boolean = (selectedTab == 1 && hasManga) || (selectedTab == 0 && hasNovels) || animeHasQueued

internal inline fun downloadQueueEmptyMessage(
    selectedTab: Int,
    hasManga: () -> Boolean,
    hasNovels: () -> Boolean,
    hasTranslations: () -> Boolean,
    translating: () -> Boolean,
    errorsOnly: Boolean = false,
): StringResource? = when {
    (selectedTab == 1 && !hasManga()) || (selectedTab == 0 && !hasNovels()) -> {
        if (errorsOnly) MR.strings.tsz_downloads_no_errors else MR.strings.information_no_downloads
    }
    selectedTab == 2 && !hasTranslations() && !translating() -> MR.strings.pref_translation_status_idle
    else -> null
}
