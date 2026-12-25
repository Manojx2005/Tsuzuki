package eu.kanade.tachiyomi.tsuzuki.anime.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuItem
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource as mokoStringResource

@Composable
internal fun AnimePlayerTopBar(
    state: AnimePlayerState,
    orientationLocked: Boolean,
    onOrientationLock: () -> Unit,
    onBack: () -> Unit,
    model: AnimePlayerModel,
    onPictureInPicture: (() -> Unit)?,
    showMenu: Boolean,
    onMenu: (Boolean) -> Unit,
    onSheet: (AnimePlayerSheet) -> Unit,
    modifier: Modifier = Modifier,
    onScreenshot: () -> Unit = {},
) {
    val tokens = TsuzukiTheme.tokens
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimePlayerIcon(
            Icons.AutoMirrored.Outlined.ArrowBack,
            mokoStringResource(MR.strings.action_webview_back),
            // Colour board: the back button sits in a soft circle.
            background = if (tokens.isDot) null else tokens.tile,
            onClick = onBack,
        )
        Column(Modifier.weight(1f).padding(start = if (tokens.isDot) 0.dp else 6.dp)) {
            if (state.title.isNotBlank()) {
                Text(
                    tsuzukiMenuLabel(state.title),
                    color = tokens.dotOn,
                    style = animeTitleStyle(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            state.episode?.let {
                Text(
                    tsuzukiMenuLabel(animeEpisodeLabel(it)),
                    color = tokens.mutedText,
                    style = animeCaptionStyle(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AnimePlayerIcon(Icons.Outlined.Subtitles, stringResource(R.string.tsz_anime_player_audio_subtitles)) {
            onSheet(AnimePlayerSheet.AUDIO_SUBS)
        }
        if (onPictureInPicture != null) {
            AnimePlayerIcon(
                Icons.Outlined.PictureInPictureAlt,
                stringResource(R.string.tsz_anime_player_picture_in_picture),
                enabled = !state.loading && !state.failed,
                onClick = onPictureInPicture,
            )
        }
        Box {
            AnimePlayerIcon(Icons.Outlined.Settings, stringResource(R.string.anime_player_open_settings)) {
                onMenu(true)
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { onMenu(false) }) {
                if (state.qualities.isNotEmpty() || state.hosters.any { !it.isPlainList }) {
                    val quality = stringResource(R.string.tsz_anime_player_quality)
                    TsuzukiMenuItem(
                        text = state.resolution?.let {
                            "$quality · " + stringResource(R.string.tsz_anime_player_quality_value, it)
                        } ?: quality,
                        onClick = {
                            onMenu(false)
                            onSheet(AnimePlayerSheet.QUALITY)
                        },
                    )
                }
                TsuzukiMenuItem(
                    text = stringResource(R.string.tsz_anime_player_video),
                    onClick = {
                        onMenu(false)
                        onSheet(AnimePlayerSheet.VIDEO)
                    },
                )
                if (state.chapters.isNotEmpty()) {
                    TsuzukiMenuItem(
                        text = stringResource(R.string.tsz_anime_player_chapters),
                        onClick = {
                            onMenu(false)
                            onSheet(AnimePlayerSheet.CHAPTERS)
                        },
                    )
                }
                TsuzukiMenuItem(
                    text = animeSleepTimerLabel(state),
                    onClick = {
                        onMenu(false)
                        onSheet(AnimePlayerSheet.SLEEP)
                    },
                )
                if (state.previous != null) {
                    TsuzukiMenuItem(
                        text = stringResource(R.string.tsz_anime_player_previous),
                        onClick = {
                            onMenu(false)
                            model.previous()
                        },
                    )
                }
                // A6.7: not offered until a frame is on screen (the resume cover is still up before that).
                if (state.revealed && !state.loading && !state.failed) {
                    TsuzukiMenuItem(
                        text = stringResource(R.string.tsz_anime_player_screenshot),
                        onClick = {
                            onMenu(false)
                            onScreenshot()
                        },
                    )
                    if (state.episode != null) {
                        TsuzukiMenuItem(
                            text = mokoStringResource(MR.strings.set_as_cover),
                            onClick = {
                                onMenu(false)
                                model.saveScreenshot(asCover = true)
                            },
                        )
                    }
                }
                TsuzukiMenuItem(
                    text = stringResource(
                        if (orientationLocked) {
                            R.string.tsz_anime_player_orientation_unlock
                        } else {
                            R.string.tsz_anime_player_orientation_lock
                        },
                    ),
                    onClick = {
                        onMenu(false)
                        onOrientationLock()
                    },
                )
                TsuzukiMenuItem(
                    text = stringResource(
                        if (state.autoplay) {
                            R.string.tsz_anime_player_autoplay_off
                        } else {
                            R.string.tsz_anime_player_autoplay_on
                        },
                    ),
                    onClick = {
                        onMenu(false)
                        model.setAutoplay(!state.autoplay)
                    },
                )
            }
        }
    }
}
