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
            val splits = (1 until layout.lineCount).any { splitsWord(text, layout.getLineStart(it)) }
            if (!splits) return size.sp
            size -= STEP
        }
        return min
    }

    private companion object {
        const val STEP = 1f
    }
}

/** Whether a line starting at [lineStart] begins inside a word. Japanese, Chinese and Korean may break anywhere. */
internal fun splitsWord(text: CharSequence, lineStart: Int): Boolean =
    lineStart in 1 until text.length && text[lineStart - 1].isWordLetter() && text[lineStart].isWordLetter()

private fun Char.isWordLetter(): Boolean = isLetterOrDigit() && when (Character.UnicodeScript.of(code)) {
    Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.HANGUL, Character.UnicodeScript.THAI,
    -> false
    else -> true
}
