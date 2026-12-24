package eu.kanade.presentation.tsuzuki.library

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillStrip
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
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
    val filters = listOf(TriState.DISABLED, TriState.ENABLED_IS, TriState.ENABLED_NOT)
    val hideMangaUi by remember { Injekt.get<BasePreferences>().hideMangaUi }.collectAsState()
    Column {
        if (!hideMangaUi || onOpenAnime != null) {
            val labels = buildList {
                add(stringResource(MR.strings.tsz_library_all))
                if (!hideMangaUi) {
                    add(stringResource(TDMR.strings.label_novels))
                    add(stringResource(TDMR.strings.label_manga))
                }
                if (onOpenAnime != null) add(stringResource(MR.strings.tsz_anime_media))
            }
            val selected = if (hideMangaUi) 0 else filters.indexOf(filter)
            val slideFrom = remember { LibraryMediaSlide.take() }
            val onSelect: (Int) -> Unit = {
                if (onOpenAnime != null && it == labels.lastIndex) {
                    LibraryMediaSlide.leave(selected)
                    onOpenAnime()
                } else {
                    onFilterChanged()
                    preferences.filterNovel().set(filters[it])
                }
            }
            if (onOpenAnime != null) {
                TsuzukiSegments(labels, selected, onSelect, slideFrom = slideFrom, compact = true)
            } else {
                TsuzukiPillStrip(labels, selected, onSelect)
            }
        }
        TsuzukiLibraryQueryPills(onApplied = onFilterChanged)
    }
}
