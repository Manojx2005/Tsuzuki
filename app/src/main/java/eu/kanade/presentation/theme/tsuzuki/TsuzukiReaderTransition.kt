package eu.kanade.presentation.theme.tsuzuki

import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.tachiyomi.R
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Reader, player and anime windows open and close with the pages' short fade; null outside Colour and Dot. */
fun tsuzukiReaderTransition(): Pair<Int, Int>? {
    val theme = Injekt.get<UiPreferences>().appTheme.get()
    if (theme != AppTheme.COLOUR && theme != AppTheme.DOT) return null
    return R.anim.tsuzuki_reader_fade_in to R.anim.tsuzuki_reader_fade_out
}
