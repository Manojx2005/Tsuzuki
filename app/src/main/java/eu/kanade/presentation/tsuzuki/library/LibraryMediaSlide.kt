package eu.kanade.presentation.tsuzuki.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import eu.kanade.presentation.tsuzuki.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.NovelsTab
import eu.kanade.tachiyomi.ui.tsuzuki.navigation.libraryLayer
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Owner 2026-11-28: Novels -> Manga slides the segment highlight, but Manga -> Anime swapped the whole tab.
 * The libraries are separate tabs with their own segment row; the one being left records its segment here and the one
 * that appears slides its highlight from it.
 */
internal object LibraryMediaSlide {
    private var from: Int? = null

    fun leave(segment: Int) {
        from = segment
    }

    fun take(): Float? = from?.toFloat().also { from = null }

    /** A quick tap back returns to a row that is still there and took nothing: the next switch must not start here. */
    fun clear() {
        from = null
    }
}

internal enum class LibraryMedia { ALL, NOVELS, MANGA, ANIME }

/** The segments under the library title, the same in every library tab. */
internal fun libraryMedia(joined: Boolean, hideManga: Boolean, anime: Boolean): List<LibraryMedia> = buildList {
    if (joined) add(LibraryMedia.ALL)
    if (!joined || !hideManga) add(LibraryMedia.NOVELS)
    if (!hideManga) add(LibraryMedia.MANGA)
    if (anime) add(LibraryMedia.ANIME)
}

/**
 * The segment to highlight: that of the tab being opened ([current]), also in the row of the tab [own] that is fading
 * out, so both rows move alike and the highlight is never seen twice.
 */
internal fun selectedLibraryMedia(
    current: Tab,
    own: Tab,
    joined: Boolean,
    hideManga: Boolean,
    filter: TriState,
): LibraryMedia = when (current.takeIf { libraryLayer(it) > 0f } ?: own) {
    AnimeLibraryTab -> LibraryMedia.ANIME
    LibraryTab -> LibraryMedia.MANGA
    else -> when {
        !joined -> LibraryMedia.NOVELS
        hideManga -> LibraryMedia.ALL
        else -> libraryMediaOf(filter)
    }
}

internal fun libraryMediaOf(filter: TriState): LibraryMedia = when (filter) {
    TriState.DISABLED -> LibraryMedia.ALL
    TriState.ENABLED_IS -> LibraryMedia.NOVELS
    TriState.ENABLED_NOT -> LibraryMedia.MANGA
}

internal fun novelFilterOf(media: LibraryMedia): TriState = when (media) {
    LibraryMedia.NOVELS -> TriState.ENABLED_IS
    LibraryMedia.MANGA -> TriState.ENABLED_NOT
    else -> TriState.DISABLED
}

/** Opens [tab] and lets its row slide on from the segment shown here; nothing happens when it is already open. */
internal fun TabNavigator.openLibrary(tab: Tab, from: Int) {
    if (current == tab) return
    LibraryMediaSlide.leave(from)
    current = tab
}

/** The segment row of the library tab [own]. */
@Composable
internal fun LibraryMediaSegments(
    media: List<LibraryMedia>,
    selected: LibraryMedia,
    own: Tab,
    onClick: (LibraryMedia) -> Unit,
) {
    val current = LocalTabNavigator.current.current
    val slideFrom = remember { LibraryMediaSlide.take() }
    LaunchedEffect(current) { if (current == own) LibraryMediaSlide.clear() }
    TsuzukiSegments(
        labels = media.map { it.label() },
        selected = media.indexOf(selected).coerceAtLeast(0),
        onClick = { onClick(media[it]) },
        slideFrom = slideFrom,
        compact = true,
    )
}

@Composable
internal fun LibraryMedia.label(): String = when (this) {
    LibraryMedia.ALL -> stringResource(MR.strings.tsz_library_all)
    LibraryMedia.NOVELS -> stringResource(TDMR.strings.label_novels)
    LibraryMedia.MANGA -> stringResource(TDMR.strings.label_manga)
    LibraryMedia.ANIME -> stringResource(MR.strings.tsz_anime_media)
}
