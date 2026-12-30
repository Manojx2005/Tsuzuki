package eu.kanade.tachiyomi.ui.download

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import tachiyomi.i18n.MR

internal enum class DownloadQueueFilter {
    All,
    Active,
    Errors,
    ;

    fun matches(status: Download.State): Boolean = when (this) {
        All -> true
        Active -> status == Download.State.DOWNLOADING || status == Download.State.QUEUE
        Errors -> status == Download.State.ERROR
    }

    fun matches(status: AnimeDownloadStatus): Boolean = when (this) {
        All -> true
        Active -> status == AnimeDownloadStatus.Queued
        Errors -> status == AnimeDownloadStatus.Failed
    }
}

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
    hasAnime: () -> Boolean = { true },
): StringResource? = when {
    (selectedTab == 1 && !hasManga()) || (selectedTab == 0 && !hasNovels()) || (selectedTab == 3 && !hasAnime()) -> {
        if (errorsOnly) MR.strings.tsz_downloads_no_errors else MR.strings.information_no_downloads
    }
    selectedTab == 2 && !hasTranslations() && !translating() -> MR.strings.pref_translation_status_idle
    else -> null
}
