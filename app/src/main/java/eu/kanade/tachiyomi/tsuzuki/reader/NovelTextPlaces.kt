package eu.kanade.tachiyomi.tsuzuki.reader

import android.text.Spanned
import android.text.style.URLSpan
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.updateLayoutParams
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.viewer.text.textview.ChapterTextBlock
import kotlin.math.max
import kotlin.math.min

/** The first character of the line at [y] pixels into the chapter, and how far below that line's top [y] is. */
internal fun ChapterTextBlock.placeAt(y: Int): Pair<Int, Int>? {
    val index = chunkViews.indexOfFirst { it.bottom > y }.takeIf { it >= 0 } ?: chunkViews.lastIndex
    val view = chunkViews.getOrNull(index) ?: return null
    val layout = view.layout ?: return null
    val inText = y - view.top - view.totalPaddingTop
    val line = layout.getLineForVertical(inText.coerceAtLeast(0))
    return (chunkStarts.getOrElse(index) { 0 } + layout.getLineStart(line)) to inText - layout.getLineTop(line)
}

/** The top of the line holding [offset], in pixels into the chapter. */
internal fun ChapterTextBlock.lineTopOf(offset: Int): Int? {
    val index = chunkStarts.indexOfLast { it <= offset }.takeIf { it >= 0 } ?: return null
    val view = chunkViews.getOrNull(index) ?: return null
    val layout = view.layout ?: return null
    val line = layout.getLineForOffset((offset - chunkStarts[index]).coerceIn(0, view.text.length))
    return view.top + view.totalPaddingTop + layout.getLineTop(line)
}

/**
 * Makes the chunks read as one text. The margins above and below belong to the chapter, not to each chunk, and the line
 * break that ends a chunk shows as one more empty line there.
 */
internal fun ChapterTextBlock.joinChunks(preferences: ReaderPreferences) {
    val density = container.resources.displayMetrics.density
    val top = (preferences.novelMarginTop.get() * density).toInt()
    val bottom = (preferences.novelMarginBottom.get() * density).toInt()
    chunkViews.forEachIndexed { index, view ->
        val isLast = index == chunkViews.lastIndex
        view.setPadding(view.paddingLeft, if (index == 0) top else 0, view.paddingRight, if (isLast) bottom else 0)
        view.updateLayoutParams<LinearLayout.LayoutParams> {
            bottomMargin = if (isLast) 0 else -view.paint.getFontMetricsInt(null)
        }
    }
}

/** Offsets of the pictures that did not load. */
internal fun ChapterTextBlock.failedPictures(): Set<Int> = chunkViews.flatMapIndexedTo(mutableSetOf()) { index, view ->
    val text = view.text as? Spanned ?: return@flatMapIndexedTo emptyList()
    text.getSpans(0, text.length, NovelImageSpan::class.java)
        .filter { (it.drawable as? NovelIllustration)?.failure != null }
        .map { chunkStarts.getOrElse(index) { 0 } + text.getSpanStart(it) }
}

/** The link at this point of the screen, with some room beside it: a footnote number is hard to hit. */
internal fun novelLinkAt(views: List<TextView>, rawX: Float, rawY: Float): Pair<TextView, URLSpan>? {
    val location = IntArray(2)
    for (view in views) {
        view.getLocationOnScreen(location)
        val x = rawX - location[0] - view.totalPaddingLeft
        val y = rawY - location[1] - view.totalPaddingTop
        val layout = view.layout ?: continue
        if (y < 0 || y >= layout.height) continue
        val text = view.text as? Spanned ?: return null
        val line = layout.getLineForVertical(y.toInt())
        val lineStart = layout.getLineStart(line)
        val lineEnd = layout.getLineEnd(line)
        val room = 8 * view.resources.displayMetrics.density
        return text.getSpans(lineStart, lineEnd, URLSpan::class.java)
            .mapNotNull { span ->
                val start = max(text.getSpanStart(span), lineStart)
                val end = min(text.getSpanEnd(span), lineEnd)
                if (start >= end) return@mapNotNull null
                val from = layout.getPrimaryHorizontal(start)
                val to = if (end == lineEnd) layout.getLineRight(line) else layout.getPrimaryHorizontal(end)
                span to distance(x, min(from, to), max(from, to))
            }
            .filter { it.second <= room }
            .minByOrNull { it.second }
            ?.let { view to it.first }
    }
    return null
}

private fun distance(x: Float, left: Float, right: Float): Float = max(0f, max(left - x, x - right))
