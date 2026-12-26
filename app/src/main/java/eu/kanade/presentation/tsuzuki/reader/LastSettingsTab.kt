package eu.kanade.presentation.tsuzuki.reader

import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow

/** The tabs the reader settings were left on. Kept while the app runs, so the next change needs no search. */
internal object LastSettingsTab {
    var manga = 0
    var novel = 0
    var novelQuick = 0
}

/** The pages of the manga reader's settings, open on the one that was used last. */
@Composable
internal fun rememberMangaSettingsPager(count: Int): PagerState {
    val pager = rememberPagerState(initialPage = LastSettingsTab.manga.coerceIn(0, count - 1)) { count }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { LastSettingsTab.manga = it }
    }
    return pager
}
