package eu.kanade.presentation.tsuzuki.anime

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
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

/** The book covers' continue button, in the same corner. */
@Composable
internal fun AnimeContinueButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = TsuzukiTheme.tokens
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(32.dp),
        shape = MaterialTheme.shapes.small,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = tokens.accent,
            contentColor = tokens.onAccent,
        ),
    ) {
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = stringResource(MR.strings.action_resume),
            modifier = Modifier.size(20.dp),
        )
    }
}
