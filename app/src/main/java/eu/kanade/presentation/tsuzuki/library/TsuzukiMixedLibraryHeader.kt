package eu.kanade.presentation.tsuzuki.library

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillStrip
import eu.kanade.presentation.tsuzuki.anime.AnimeLibraryTab
import eu.kanade.presentation.tsuzuki.anime.PrewarmAnimeLibrary
import eu.kanade.tachiyomi.ui.library.NovelsTab
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Uses the existing novel filter so searches, categories, selection and DB paging agree. */
@Composable
fun TsuzukiMixedLibraryHeader(
    onFilterChanged: () -> Unit,
    onOpenAnime: (() -> Unit)? = null,
) {
    val preferences = remember { Injekt.get<LibraryPreferences>() }
    val filter by preferences.filterNovel().collectAsState()
    val hideMangaUi by remember { Injekt.get<BasePreferences>().hideMangaUi }.collectAsState()
    val tabNavigator = LocalTabNavigator.current
    PrewarmAnimeLibrary()
    Column {
        if (!hideMangaUi || onOpenAnime != null) {
            // Without manga, All is every book there is.
            val media = libraryMedia(joined = true, hideManga = hideMangaUi, anime = onOpenAnime != null)
            val selected = selectedLibraryMedia(tabNavigator.current, NovelsTab, true, hideMangaUi, filter)
            val onSelect: (LibraryMedia) -> Unit = {
                if (it == LibraryMedia.ANIME) {
                    if (tabNavigator.current != AnimeLibraryTab) {
                        LibraryMediaSlide.leave(media.indexOf(selected))
                        onOpenAnime?.invoke()
                    }
                } else {
                    onFilterChanged()
                    preferences.filterNovel().set(novelFilterOf(it))
                    // A quick tap while this page is still fading out towards Anime brings it back.
                    tabNavigator.current = NovelsTab
                }
            }
            if (onOpenAnime != null) {
                LibraryMediaSegments(media, selected, NovelsTab, onSelect)
            } else {
                TsuzukiPillStrip(media.map { it.label() }, media.indexOf(selected), { onSelect(media[it]) })
            }
        }
        TsuzukiLibraryQueryPills(onApplied = onFilterChanged)
    }
}
