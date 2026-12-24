package eu.kanade.tachiyomi.tsuzuki.reader

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.text.Layout
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ImageSpan
import android.util.TypedValue
import android.widget.TextView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import androidx.core.graphics.withTranslation
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTokens
import eu.kanade.presentation.theme.tsuzuki.textContrast
import eu.kanade.presentation.theme.tsuzuki.tsuzukiTokensFor
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.ThemeUtils
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Locale
import kotlin.math.ceil

/** A picture has this character in the reader's text; it is not something to copy. */
internal const val PICTURE_CHAR = '\uFFFC'

internal fun String.withoutPictures(): String =
    if (PICTURE_CHAR in this) filterNot { it == PICTURE_CHAR } else this

internal data class FailedPictureColors(
    val fill: Int,
    val line: Int,
    val ink: Int,
    val muted: Int,
    val accent: Int,
)

/** Dot has its own tile; Colour lifts the box from the page the reader chose, as the chapter-end card does. */
internal fun failedPictureColors(tokens: TsuzukiTokens, pageArgb: Int, inkArgb: Int): FailedPictureColors {
    if (tokens.isDot) {
        return FailedPictureColors(
            fill = tokens.tile.toArgb(),
            line = (tokens.tileBorder ?: tokens.track).toArgb(),
            ink = tokens.dotOn.toArgb(),
            muted = tokens.mutedText.toArgb(),
            accent = tokens.accent.toArgb(),
        )
    }
    val page = Color(pageArgb)
    val ink = Color(inkArgb)
    val fill = lerp(page, ink, 0.08f)
    return FailedPictureColors(
        fill = fill.toArgb(),
        line = lerp(page, ink, 0.18f).toArgb(),
        ink = inkArgb,
        muted = lerp(page, ink, 0.74f).toArgb(),
        accent = (if (textContrast(tokens.accent, fill) >= 3f) tokens.accent else ink).toArgb(),
    )
}

internal class FailedPictureLook(val dot: Boolean, val colors: FailedPictureColors)

internal fun failedPictureLook(activity: Activity, preferences: ReaderPreferences): FailedPictureLook {
    val ui = Injekt.get<UiPreferences>()
    val tokens = tsuzukiTokensFor(ui.appTheme.get(), Color(ui.tsuzukiColourAccent.get()))
    val (page, ink) = ThemeUtils.getThemeColors(activity, preferences, preferences.novelTheme.get())
    return FailedPictureLook(tokens.isDot, failedPictureColors(tokens, page, ink))
}

/** Read by assets/novel-reader/failed-pictures.js; part of the live style so a page theme change recolours it. */
internal fun failedPictureCss(look: FailedPictureLook): String = with(look.colors) {
    ":root { --tsz-picture-fill: ${novelCssColor(fill)}; --tsz-picture-line: ${novelCssColor(line)}; " +
        "--tsz-picture-ink: ${novelCssColor(ink)}; --tsz-picture-muted: ${novelCssColor(muted)}; " +
        "--tsz-picture-accent: ${novelCssColor(accent)}; " +
        "--tsz-picture-font: ${if (look.dot) "monospace" else "sans-serif"}; " +
        "--tsz-picture-case: ${if (look.dot) "uppercase" else "none"}; }"
}

/** The text view's box for a picture that did not load (board pictures-2026-12, "failed-picture"). */
internal class FailedPictureDrawable(
    context: Context,
    private val look: () -> FailedPictureLook,
    val onRetry: () -> Unit,
) : Drawable() {

    private val density = context.resources.displayMetrics.density
    private val dot = look().dot
    val label = context.stringResource(MR.strings.tsz_reader_picture_failed)
    val retryLabel = context.stringResource(MR.strings.tsz_reader_picture_try_again)

    var isRetrying = false

    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13f, context.resources.displayMetrics)
        val font = if (dot) R.font.lnr_space_mono_bold else R.font.lnr_manrope
        typeface = runCatching { ResourcesCompat.getFont(context, font) }.getOrNull()
        if (!dot) fontVariationSettings = "'wght' 700"
    }
    private val shape = Paint(Paint.ANTI_ALIAS_FLAG)
    private val icon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val brokenPath = PathParser.createPathFromPathData(BROKEN_PICTURE)
    private val retryPath = PathParser.createPathFromPathData(RETRY)

    private var laidOutWidth = -1
    private var labelLayout: StaticLayout? = null
    private var retryLayout: StaticLayout? = null
    private var retryWidth = 0f

    /** Everything right of this x is "Try again". */
    fun isRetryAt(x: Float): Boolean = x in (bounds.width() - dp(6) - retryWidth)..bounds.width().toFloat()

    fun heightFor(width: Int): Int {
        layOut(width)
        val textHeight = maxOf(labelLayout?.height ?: 0, retryLayout?.height ?: 0)
        return maxOf(dp(56), textHeight + dp(16)).toInt()
    }

    private fun layOut(width: Int) {
        if (width == laidOutWidth) return
        laidOutWidth = width
        val fixed = dp(16 + 20 + 12 + 12 + 6)
        val retryText = cased(retryLabel)
        val retryTextWidth = text.measureText(retryText).coerceAtMost(((width - fixed) / 2f).coerceAtLeast(1f))
        retryLayout = lines(retryText, retryTextWidth)
        retryWidth = retryTextWidth + dp(12 + 18 + 8 + 12)
        labelLayout = lines(cased(label), width - fixed - retryWidth)
    }

    private fun lines(value: String, width: Float): StaticLayout =
        StaticLayout.Builder.obtain(value, 0, value.length, text, kotlin.math.ceil(width).toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

    override fun draw(canvas: Canvas) {
        val width = bounds.width().toFloat()
        val height = bounds.height().toFloat()
        layOut(bounds.width())
        val colors = look().colors

        val half = density / 2f
        shape.style = Paint.Style.FILL
        shape.color = colors.fill
        canvas.drawRoundRect(half, half, width - half, height - half, dp(18), dp(18), shape)
        shape.style = Paint.Style.STROKE
        shape.strokeWidth = density
        shape.color = colors.line
        canvas.drawRoundRect(half, half, width - half, height - half, dp(18), dp(18), shape)

        icon.color = colors.muted
        drawIcon(canvas, brokenPath, dp(16), height, dp(20))
        drawText(canvas, labelLayout, dp(16 + 20 + 12), height, colors.ink)

        val action = if (isRetrying) Color(colors.accent).copy(alpha = 0.5f).toArgb() else colors.accent
        val start = width - dp(6) - retryWidth + dp(12)
        icon.color = action
        drawIcon(canvas, retryPath, start, height, dp(18))
        drawText(canvas, retryLayout, start + dp(18 + 8), height, action)
    }

    private fun drawIcon(canvas: Canvas, path: android.graphics.Path, x: Float, height: Float, size: Float) {
        canvas.withTranslation(x, (height - size) / 2f) {
            scale(size / 24f, size / 24f)
            drawPath(path, icon)
        }
    }

    private fun drawText(canvas: Canvas, layout: StaticLayout?, x: Float, height: Float, ink: Int) {
        layout ?: return
        text.color = ink
        canvas.withTranslation(x, (height - layout.height) / 2f) { layout.draw(this) }
    }

    private fun cased(value: String) = if (dot) value.uppercase(Locale.getDefault()) else value

    private fun dp(value: Int): Float = value * density

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java", ReplaceWith("PixelFormat.TRANSLUCENT", "android.graphics.PixelFormat"))
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val BROKEN_PICTURE = "M4 5h16v14H4zM4 16l5-5 3 3M14 12l2-2 4 4M4 3l16 18"
        const val RETRY = "M20 12a8 8 0 1 1-2.5-5.8M20 4v5h-5"
    }
}

/**
 * The reader's picture span. Pictures draw as before; the failed box sits in the middle of its line, since the
 * reader's line spacing also stretches picture lines.
 */
/** The height to ask for, so that a line of [lineScale] spacing is as tall as the picture and leaves no gap. */
internal fun pictureLineHeight(pictureHeight: Int, lineScale: Float): Int =
    if (lineScale > 0f) ceil(pictureHeight / lineScale).toInt() else pictureHeight

internal class NovelImageSpan(private val picture: Drawable, source: String) : ImageSpan(picture, source) {

    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
        val width = super.getSize(paint, text, start, end, fm)
        if (fm != null) {
            // Android leaves the spacing out on the last line.
            val scale = (picture as? NovelIllustration)?.lineScale?.takeIf { end < (text?.length ?: 0) } ?: 1f
            fm.ascent = -pictureLineHeight(picture.bounds.height(), scale)
            fm.top = fm.ascent
        }
        return width
    }

    override fun draw(
        canvas: Canvas,
        text: CharSequence?,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    ) {
        canvas.withTranslation(x, top + (bottom - top - picture.bounds.height()) / 2f) { picture.draw(this) }
    }

    override fun getContentDescription(): CharSequence? =
        (picture as? NovelIllustration)?.failure?.label ?: super.getContentDescription()
}

/** The failed picture whose "Try again" is at this point of the screen. */
internal fun failedPictureRetryAt(views: List<TextView>, rawX: Float, rawY: Float): FailedPictureDrawable? {
    val location = IntArray(2)
    for (view in views) {
        view.getLocationOnScreen(location)
        val x = rawX - location[0] - view.totalPaddingLeft
        val y = rawY - location[1] - view.totalPaddingTop
        val layout = view.layout ?: continue
        if (y < 0 || y >= layout.height) continue
        val text = view.text as? Spanned ?: return null
        val line = layout.getLineForVertical(y.toInt())
        text.getSpans(layout.getLineStart(line), layout.getLineEnd(line), NovelImageSpan::class.java).forEach { span ->
            val failure = (span.drawable as? NovelIllustration)?.failure ?: return@forEach
            val start = text.getSpanStart(span)
            if (layout.getLineForOffset(start) != line) return@forEach
            if (failure.isRetryAt(x - layout.getPrimaryHorizontal(start))) return failure
        }
        return null
    }
    return null
}
