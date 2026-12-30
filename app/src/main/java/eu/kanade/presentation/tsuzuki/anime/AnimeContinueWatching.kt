package eu.kanade.presentation.tsuzuki.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Plays [anime]'s next episode, as Watch's Continue tile does; null while no button should show: the book library's
 * "Continue reading button" is off, titles are being selected, or everything is watched.
 */
@Composable
internal fun rememberContinueWatching(anime: Anime, selecting: Boolean): (() -> Unit)? {
    val enabled by remember { Injekt.get<LibraryPreferences>().showContinueReadingButton }.collectAsState()
    if (!enabled || selecting || anime.seenCount >= anime.totalCount) return null
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return {
        scope.launch {
            val next = Injekt.get<AnimeLibraryStore>().observeEpisodes(anime.id).first().resume
            if (next == null) {
                context.toast(context.getString(R.string.tsz_anime_lib_no_next))
            } else {
                openAnime(context, anime.id, next.id)
            }
        }
    }
}
