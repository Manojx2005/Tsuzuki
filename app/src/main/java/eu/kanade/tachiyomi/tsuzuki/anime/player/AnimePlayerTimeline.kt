package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel

@Composable
internal fun AnimePlayerTimeline(
    state: AnimePlayerState,
    drag: AnimeSeekDrag,
    onSeek: (Double) -> Unit,
    onInteract: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = TsuzukiTheme.tokens
    // Another episode, or the controls going away, ends the drag without a seek.
    DisposableEffect(state.episode?.id) { onDispose { drag.fraction = null } }
    // The slider runs from the right in right-to-left layouts; the drawn bar has to run with the finger.
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val duration = state.duration
    val progress = if (duration > 0) (state.position / duration).toFloat().coerceIn(0f, 1f) else 0f
    val buffered = if (duration > 0) (state.bufferedUntil / duration).toFloat().coerceIn(0f, 1f) else 0f
    val current = drag.fraction ?: progress
    // AY5 chapter ticks: where each chapter of the merged list (file chapters, source stamps, AniSkip) starts.
    val ticks = remember(state.chapters, duration) { state.chapters.tickFractions(duration) }
    // The chapter under the playhead (or under the finger while scrubbing), beside the time when there is room.
    val chapterName = state.chapters.chapterAt(current * duration)?.name
    val timeStyle = animeTimeStyle()
    BoxWithConstraints(modifier) {
        val roomForChapter = maxWidth >= ANIME_CHAPTER_LABEL_MIN_WIDTH
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(DateUtils.formatElapsedTime((current * duration).toLong()), color = tokens.dotOn, style = timeStyle)
            if (roomForChapter && chapterName != null) {
                Text(
                    tsuzukiMenuLabel(chapterName),
                    color = tokens.mutedText,
                    style = timeStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            }
            Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                AnimeScrubber(
                    current,
                    buffered,
                    ticks,
                    Modifier.fillMaxWidth().height(20.dp)
                        .onGloballyPositioned { drag.bar = Rect(it.positionInRoot(), it.size.toSize()) }
                        .graphicsLayer { scaleX = if (rtl) -1f else 1f },
                )
                Slider(
                    value = current,
                    onValueChange = {
                        onInteract()
                        drag.fraction = it
                    },
                    onValueChangeFinished = {
                        drag.fraction?.let { onSeek(it * duration) }
                        drag.fraction = null
                    },
                    enabled = duration > 0 && !state.loading,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.Transparent,
                        disabledThumbColor = Color.Transparent,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent,
                        disabledActiveTrackColor = Color.Transparent,
                        disabledInactiveTrackColor = Color.Transparent,
                    ),
                )
            }
            Text(
                "−" + DateUtils.formatElapsedTime(((1f - current) * duration).toLong()),
                color = tokens.mutedText,
                style = timeStyle,
            )
        }
    }
}

/** Below this width (portrait phones) the seek bar keeps its chapter ticks but drops the chapter name. */
private val ANIME_CHAPTER_LABEL_MIN_WIDTH = 520.dp

/** Board scrubber: flat track, buffered, played (accent) and a round thumb; white ticks where chapters start. */
@Composable
private fun AnimeScrubber(progress: Float, buffered: Float, ticks: List<Float>, modifier: Modifier) {
    val tokens = TsuzukiTheme.tokens
    val dot = tokens.isDot
    val bufferedColor = tokens.dotOn.copy(alpha = if (dot) 0.24f else 0.36f)
    Canvas(modifier) {
        val thickness = (if (dot) 4.dp else 5.dp).toPx()
        val radius = if (dot) CornerRadius.Zero else CornerRadius(thickness / 2)
        val top = (size.height - thickness) / 2
        fun bar(fraction: Float, color: Color) {
            if (fraction <= 0f) return
            drawRoundRect(color, Offset(0f, top), Size(size.width * fraction.coerceIn(0f, 1f), thickness), radius)
        }
        bar(1f, tokens.track)
        bar(buffered, bufferedColor)
        bar(progress, tokens.accent)
        val tickWidth = 2.dp.toPx()
        val tickHeight = 10.dp.toPx()
        ticks.forEach { fraction ->
            drawRect(
                tokens.dotOn.copy(alpha = 0.6f),
                Offset(
                    (size.width * fraction - tickWidth / 2).coerceIn(0f, size.width - tickWidth),
                    (size.height - tickHeight) / 2,
                ),
                Size(tickWidth, tickHeight),
            )
        }
        val center = Offset(size.width * progress.coerceIn(0f, 1f), size.height / 2)
        if (dot) {
            drawCircle(tokens.accent, 7.dp.toPx(), center)
        } else {
            drawCircle(tokens.background, 8.dp.toPx(), center)
            drawCircle(tokens.accent, 5.dp.toPx(), center)
        }
    }
}
