package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme

/** The finger on the seek bar. */
@Stable
internal class AnimeSeekDrag {
    /** Where the finger is, 0–1 of the video; null while it isn't dragging. */
    var fraction by mutableStateOf<Float?>(null)

    /** The drawn bar, in the coordinates of the composition root. */
    var bar by mutableStateOf(Rect.Zero)
}

/**
 * P3.7 (board `pictures-2026-12/png/seek-preview.png`): while the finger drags the seek bar, the picture of that
 * moment above the bar and its time below the picture, over the thumb but inside the screen. Without a picture the
 * time stays alone in the same place. TalkBack skips it: the slider already says where it is.
 */
@Composable
internal fun AnimeSeekPreviewOverlay(drag: AnimeSeekDrag, duration: Double, pictures: AnimeSeekBitmaps?) {
    LaunchedEffect(drag, duration, pictures) {
        if (pictures == null) return@LaunchedEffect
        try {
            snapshotFlow { drag.fraction }.collect { pictures.show(it?.times(duration)) }
        } finally {
            pictures.show(null)
        }
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        val fraction = drag.fraction ?: return@Box
        val tokens = TsuzukiTheme.tokens
        val insets = WindowInsets.safeDrawing
        Layout(
            content = {
                Text(
                    DateUtils.formatElapsedTime((fraction * duration).toLong()),
                    color = tokens.dotOn,
                    // The video behind it can be bright.
                    style = animeTimeStyle().copy(
                        fontSize = 15.sp,
                        shadow = Shadow(tokens.background, blurRadius = 8f),
                    ),
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics {},
                )
                if (pictures != null) AnimeSeekPictureFrame(pictures)
            },
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val time = measurables[0].measure(loose)
            val picture = measurables.getOrNull(1)?.measure(loose)
            layout(constraints.maxWidth, constraints.maxHeight) {
                val bar = drag.bar.translate(-origin)
                val margin = SCREEN_MARGIN.roundToPx()
                val width = PICTURE_WIDTH.roundToPx()
                val left = animeSeekLeft(
                    centre = animeSeekCentre(fraction, bar.left, bar.width, layoutDirection == LayoutDirection.Rtl),
                    width = width,
                    from = insets.getLeft(this, layoutDirection) + margin,
                    to = constraints.maxWidth - insets.getRight(this, layoutDirection) - margin,
                )
                val timeTop = (bar.center.y - TIME_ABOVE_BAR.toPx()).toInt() - time.height
                time.place(left + (width - time.width) / 2, timeTop)
                picture?.place(
                    left,
                    (timeTop - TIME_BELOW_PICTURE.roundToPx() - picture.height)
                        .coerceAtLeast(insets.getTop(this)),
                )
            }
        }
    }
}

/** The framed picture; empty while it loads, so it doesn't blink from one sheet to the next. */
@Composable
private fun AnimeSeekPictureFrame(pictures: AnimeSeekBitmaps) {
    val shown by pictures.picture.collectAsState()
    val current = shown
    if (current == AnimeSeekPicture.None) return
    val tokens = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(PICTURE_CORNER)
    Box(
        Modifier.size(PICTURE_WIDTH, PICTURE_HEIGHT)
            .background(tokens.background, shape)
            .border(PICTURE_BORDER, tokens.dotOn, shape)
            .padding(PICTURE_BORDER)
            .clip(RoundedCornerShape(PICTURE_CORNER - PICTURE_BORDER)),
    ) {
        if (current is AnimeSeekPicture.Ready) {
            Image(
                bitmap = current.picture,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private val PICTURE_WIDTH = 160.dp
private val PICTURE_HEIGHT = 90.dp
private val PICTURE_CORNER = 14.dp
private val PICTURE_BORDER = 2.dp
private val TIME_BELOW_PICTURE = 6.dp
private val TIME_ABOVE_BAR = 16.dp
private val SCREEN_MARGIN = 8.dp
