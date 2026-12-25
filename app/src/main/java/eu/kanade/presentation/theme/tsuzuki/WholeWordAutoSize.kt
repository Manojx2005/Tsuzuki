package eu.kanade.presentation.theme.tsuzuki

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** The largest size from [max] down to [min] at which no word is split over two lines. Give the style an em line height. */
internal data class WholeWordAutoSize(val min: TextUnit, val max: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = max.value
        while (size > min.value) {
            val layout = performLayout(constraints, text, size.sp)
            val last = layout.lineCount - 1
            val splits = (1..last).any { splitsWord(text, layout.getLineStart(it)) } ||
                last >= 0 && layout.isLineEllipsized(last) &&
                cutsOnlyWord(text, layout.getLineStart(last), layout.getLineEnd(last, visibleEnd = true))
            if (!splits) return size.sp
            size -= STEP
        }
        return min
    }

    private companion object {
        const val STEP = 1f
    }
}

/** The label of a small tile with two lines: [short] where [title] is too long for it, as in German and French. */
internal fun tileLabel(title: String, short: String?): String =
    short?.takeIf { title.length > TILE_LABEL_LETTERS } ?: title

private const val TILE_LABEL_LETTERS = 16

/** Whether a line starting at [lineStart] begins inside a word. Japanese, Chinese and Korean may break anywhere. */
internal fun splitsWord(text: CharSequence, lineStart: Int): Boolean =
    lineStart in 1 until text.length && text[lineStart - 1].isWordLetter() && text[lineStart].isWordLetter()

/** Whether a line shown from [lineStart] to [visibleEnd] holds a single word, and its end is cut off. */
internal fun cutsOnlyWord(text: CharSequence, lineStart: Int, visibleEnd: Int): Boolean =
    splitsWord(text, visibleEnd) && text.subSequence(lineStart, visibleEnd).none(Char::isWhitespace)

private fun Char.isWordLetter(): Boolean = isLetterOrDigit() && when (Character.UnicodeScript.of(code)) {
    Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.HANGUL, Character.UnicodeScript.THAI,
    -> false
    else -> true
}
