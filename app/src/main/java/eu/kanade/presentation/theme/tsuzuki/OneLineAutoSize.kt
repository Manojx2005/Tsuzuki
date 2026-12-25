package eu.kanade.presentation.theme.tsuzuki

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Shrinks a one-line label from [max] down to [min] only when its end would be cut off. Use with one line and an
 * ellipsis. [TextAutoSize.StepBased] alone searches from the middle, five layouts for each label even when [max] fits;
 * with the nine labels of the bottom bar and a switch that was 6 ms of the first frame when going back to a tab.
 */
internal data class OneLineAutoSize(
    val min: TextUnit,
    val max: TextUnit,
    val step: TextUnit = 0.5.sp,
) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val layout = performLayout(constraints, text, max)
        if (layout.lineCount == 0 || !layout.isLineEllipsized(0)) return max
        var size = with(TextAutoSize.StepBased(minFontSize = min, maxFontSize = max, stepSize = step)) {
            getFontSize(constraints, text)
        }
        // The search can stop at a size whose last letter is still cut off by a fraction of a pixel.
        while (size.value > min.value && performLayout(constraints, text, size).isLineEllipsized(0)) {
            size = maxOf(size.value - step.value, min.value).sp
        }
        return size
    }
}
