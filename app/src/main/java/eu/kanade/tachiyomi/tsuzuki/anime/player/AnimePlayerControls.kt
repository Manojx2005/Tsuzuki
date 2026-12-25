package eu.kanade.tachiyomi.tsuzuki.anime.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource as mokoStringResource

@Composable
internal fun AnimePlayerTransport(
    state: AnimePlayerState,
    model: AnimePlayerModel,
    modifier: Modifier,
    onInteract: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(72.dp)) {
        val step = state.settings.seekStep
        AnimeSeekButton(step, forward = false) {
            onInteract()
            model.seekBy(-step)
        }
        // Owner board comment: no circle around play/pause; a bare large icon, white in Dot, accent in Colour.
        val size = if (tokens.isDot) 76.dp else 80.dp
        IconButton(
            onClick = {
                onInteract()
                model.togglePlayback()
            },
            modifier = Modifier.size(size),
        ) {
            Icon(
                if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (state.playing) {
                    mokoStringResource(MR.strings.action_pause)
                } else {
                    mokoStringResource(MR.strings.tsz_widget_listening_play)
                },
                modifier = Modifier.size(if (tokens.isDot) 52.dp else 54.dp),
                tint = if (tokens.isDot) tokens.dotOn else tokens.accent,
            )
        }
        AnimeSeekButton(step, forward = true) {
            onInteract()
            model.seekBy(step)
        }
    }
}

@Composable
private fun AnimeSeekButton(seconds: Int, forward: Boolean, onClick: () -> Unit) {
    val tokens = TsuzukiTheme.tokens
    Surface(
        onClick = onClick,
        modifier = Modifier.size(56.dp),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = tokens.dotOn,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                Icons.Outlined.Replay,
                stringResource(
                    if (forward) R.string.tsz_anime_player_forward_seconds else R.string.tsz_anime_player_back_seconds,
                    seconds,
                ),
                modifier = Modifier.size(30.dp).graphicsLayer { if (forward) scaleX = -1f },
            )
            Text(
                seconds.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (tokens.isDot) 10.sp else 11.sp,
                    fontWeight = if (tokens.isDot) FontWeight.Normal else FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
internal fun AnimePlayerControlsRow(
    state: AnimePlayerState,
    onLock: () -> Unit,
    onSheet: (AnimePlayerSheet) -> Unit,
    onNext: () -> Unit,
) {
    val speed = stringResource(R.string.tsz_anime_player_speed_value, formatAnimeSpeed(state.settings.speed))
    val lock = stringResource(R.string.tsz_anime_player_lock_short)
    val episodes = stringResource(R.string.tsz_anime_player_episodes).takeIf { state.episodes.isNotEmpty() }
    val audio = stringResource(R.string.tsz_anime_player_audio_subtitles)
    val next = stringResource(R.string.tsz_anime_player_next).takeIf { state.next != null }
    val gap = if (TsuzukiTheme.tokens.isDot) 4.dp else 6.dp
    // The labels to leave out when the row is too narrow, the least needed first.
    val optional = listOfNotNull(audio, lock, episodes)
    val widths = listOfNotNull(speed, lock, episodes, audio).associateWith { animePlayerActionWidth(it) }
    val nextWidth = next?.let { animePlayerActionWidth(it, filled = true) + gap } ?: 0.dp
    val total = widths.values.fold(nextWidth) { sum, width -> sum + width + gap }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val hidden = animeHiddenLabels(maxWidth.value, total.value, optional.map { widths.getValue(it).value })
        val compact = maxWidth < 680.dp || hidden == null
        val iconOnly = optional.take(hidden.takeUnless { compact } ?: 0)
        Row(
            modifier = if (compact) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimePlayerAction(
                Icons.Outlined.Speed,
                speed,
            ) { onSheet(AnimePlayerSheet.SPEED) }
            AnimePlayerAction(
                Icons.Outlined.Lock,
                lock.takeIf { it !in iconOnly },
                description = stringResource(R.string.tsz_anime_player_lock),
                onClick = onLock,
            )
            if (compact) Spacer(Modifier.width(16.dp)) else Spacer(Modifier.weight(1f))
            if (episodes != null) {
                AnimePlayerAction(Icons.Outlined.GridView, episodes.takeIf { it !in iconOnly }, episodes) {
                    onSheet(AnimePlayerSheet.EPISODES)
                }
            }
            AnimePlayerAction(Icons.Outlined.Subtitles, audio.takeIf { it !in iconOnly }, audio) {
                onSheet(AnimePlayerSheet.AUDIO_SUBS)
            }
            if (next != null) {
                AnimePlayerAction(
                    Icons.Filled.SkipNext,
                    next,
                    filled = true,
                    onClick = onNext,
                )
            }
        }
    }
}

/** How wide [AnimePlayerAction] is with [label] beside its icon. */
@Composable
private fun animePlayerActionWidth(label: String, filled: Boolean = false): Dp {
    val text = rememberTextMeasurer(cacheSize = 1)
        .measure(tsuzukiMenuLabel(label), animeActionStyle(bold = filled), maxLines = 1, softWrap = false)
    val padding = if (filled) animeFilledActionPadding() else animeActionPadding()
    // 18 dp icon, 8 dp to the text, and 1 dp so rounding never cuts the last letter.
    return with(LocalDensity.current) { text.size.width.toDp() } + padding * 2 + 27.dp
}

/**
 * How many labels to leave out so a row [total] wide fits in [available], in the order of [labelled], the widths of
 * the actions with their label (all in dp). Null when it doesn't fit even with icons only.
 */
internal fun animeHiddenLabels(available: Float, total: Float, labelled: List<Float>): Int? {
    var width = total
    if (width <= available) return 0
    labelled.forEachIndexed { index, action ->
        width -= action - ANIME_ICON_ACTION_WIDTH
        if (width <= available) return index + 1
    }
    return null
}

/** An action without a label takes the 48 dp a touch target needs. */
private const val ANIME_ICON_ACTION_WIDTH = 48f

/** A bottom-row action: icon + label, 44 dp tall; Dot is square-cornered and uppercase, Colour a pill. */
@Composable
internal fun AnimePlayerAction(
    icon: ImageVector,
    label: String?,
    description: String? = null,
    filled: Boolean = false,
    framed: Boolean = false,
    onClick: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    val shape = animeControlShape()
    val content = if (filled) tokens.onAccent else tokens.dotOn
    Surface(
        onClick = onClick,
        shape = shape,
        color = when {
            filled -> tokens.accent
            framed -> tokens.tile
            else -> Color.Transparent
        },
        border = tokens.tileBorder?.takeIf { framed }?.let { BorderStroke(1.dp, it) },
        contentColor = content,
    ) {
        Row(
            Modifier.heightIn(min = 44.dp).padding(
                if (label == null) {
                    PaddingValues(10.dp)
                } else {
                    PaddingValues(
                        horizontal = if (filled) animeFilledActionPadding() else animeActionPadding(),
                    )
                },
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                icon,
                contentDescription = description ?: label,
                modifier = Modifier.size(
                    if (label ==
                        null
                    ) {
                        22.dp
                    } else {
                        18.dp
                    },
                ),
            )
            if (label != null) {
                Text(
                    tsuzukiMenuLabel(label),
                    style = animeActionStyle(bold = filled),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun AnimePlayerIcon(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    background: Color? = null,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(44.dp).then(
            if (background != null) Modifier.background(background, CircleShape) else Modifier,
        ),
    ) {
        Icon(
            icon,
            contentDescription = description,
            modifier = Modifier.size(22.dp),
            tint = TsuzukiTheme.tokens.dotOn.copy(alpha = if (enabled) 1f else 0.38f),
        )
    }
}

/** The board's two corner styles: Dot keeps the tile radius, Colour rounds controls into pills. */
@Composable
internal fun animeControlShape(): Shape {
    val tokens = TsuzukiTheme.tokens
    return if (tokens.isDot) RoundedCornerShape(tokens.tileRadius) else RoundedCornerShape(percent = 50)
}

@Composable
private fun animeActionPadding() = if (TsuzukiTheme.tokens.isDot) 12.dp else 14.dp

@Composable
private fun animeFilledActionPadding() = if (TsuzukiTheme.tokens.isDot) 14.dp else 18.dp

@Composable
internal fun animeTitleStyle(): TextStyle = if (TsuzukiTheme.tokens.isDot) {
    MaterialTheme.typography.displaySmall.copy(fontSize = 22.sp, lineHeight = 24.sp)
} else {
    MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 30.sp)
}

@Composable
internal fun animeCaptionStyle(): TextStyle = if (TsuzukiTheme.tokens.isDot) {
    MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.sp)
} else {
    MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold)
}

@Composable
internal fun animeActionStyle(bold: Boolean = false): TextStyle = if (TsuzukiTheme.tokens.isDot) {
    MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        letterSpacing = 1.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )
} else {
    MaterialTheme.typography.labelLarge.copy(
        fontSize = 13.sp,
        fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Bold,
    )
}

@Composable
internal fun animeTimeStyle(): TextStyle = if (TsuzukiTheme.tokens.isDot) {
    MaterialTheme.typography.headlineSmall.copy(fontSize = 16.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
} else {
    MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
}

/** "E3 · Title" when the episode has a whole number, otherwise its name (the board's season isn't known). */
@Composable
internal fun animeEpisodeLabel(episode: Episode): String {
    val number = episode.episodeNumber.takeIf { it.isFinite() && it >= 0 && it % 1.0 == 0.0 }?.toLong()
    return number?.let { stringResource(R.string.tsz_anime_player_episode_label, it.toString(), episode.name) }
        ?: episode.name
}
