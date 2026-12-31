package eu.kanade.tachiyomi.ui.tsuzuki.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillStrip
import eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.tsuzuki.anime.AnimeLibraryTab
import eu.kanade.presentation.tsuzuki.anime.PrewarmAnimeLibrary
import eu.kanade.presentation.tsuzuki.library.LibraryMedia
import eu.kanade.presentation.tsuzuki.library.LibraryMediaSegments
import eu.kanade.presentation.tsuzuki.library.label
import eu.kanade.presentation.tsuzuki.library.libraryMedia
import eu.kanade.presentation.tsuzuki.library.openLibrary
import eu.kanade.presentation.tsuzuki.library.selectedLibraryMedia
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.NovelsTab
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Board "LibraryList": Novels / Manga switch under the library title. The Tsuzuki nav has Home
 * instead of the two library tabs, so this is how the manga library is reached when the
 * libraries aren't combined. Hidden with the combined library, with manga UI hidden, and in the
 * legacy themes. Anime joins once it lands.
 */
@Composable
fun TsuzukiLibraryMediaSwitch(isManga: Boolean, onLeave: () -> Unit) {
    if (TsuzukiTheme.tokens.style == TsuzukiStyle.NONE) return
    val libraryPreferences = remember { Injekt.get<LibraryPreferences>() }
    val basePreferences = remember { Injekt.get<BasePreferences>() }
    val joined by libraryPreferences.joinedLibrary.collectAsState()
    val hideMangaUi by basePreferences.hideMangaUi.collectAsState()
    val tabNavigator = LocalTabNavigator.current
    PrewarmAnimeLibrary()
    androidx.compose.foundation.layout.Column {
        if ((!joined && !hideMangaUi) || TsuzukiAnime.enabled) {
            val media = libraryMedia(joined = false, hideManga = joined || hideMangaUi, anime = TsuzukiAnime.enabled)
            val own = if (isManga) LibraryTab else NovelsTab
            val selected = selectedLibraryMedia(tabNavigator.current, own, false, hideMangaUi, TriState.DISABLED)
            val onSelect: (LibraryMedia) -> Unit = {
                val tab = when (it) {
                    LibraryMedia.ANIME -> AnimeLibraryTab
                    LibraryMedia.MANGA -> LibraryTab
                    else -> NovelsTab
                }
                if (tab != own) onLeave()
                tabNavigator.openLibrary(tab, from = media.indexOf(selected).coerceAtLeast(0))
            }
            if (TsuzukiAnime.enabled) {
                LibraryMediaSegments(media, selected, own, onSelect)
            } else {
                TsuzukiPillStrip(
                    media.map { it.label() },
                    media.indexOf(selected).coerceAtLeast(0),
                    { onSelect(media[it]) },
                )
            }
        }
        if (!isManga) eu.kanade.presentation.tsuzuki.library.TsuzukiLibraryQueryPills()
    }
}
