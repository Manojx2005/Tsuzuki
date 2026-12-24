package eu.kanade.tachiyomi.tsuzuki.reader

import android.view.View
import androidx.core.widget.NestedScrollView
import kotlin.math.roundToInt

/** The setting's steps: 0 is "Default", where each view keeps its own distance; 1 to 10 are tenths of the screen. */
internal val VOLUME_KEY_SCROLL_RANGE = 0..10

/**
 * The share of the visible screen one press of a volume key scrolls, or null where the setting has no say: at "Default"
 * and in [paged] mode, which always turns one page.
 */
internal fun volumeKeyShare(amount: Int, paged: Boolean = false): Double? =
    if (paged || amount <= 0) null else amount.coerceAtMost(VOLUME_KEY_SCROLL_RANGE.last) / 10.0

/** The same as pixels of a text view of this [height], negative towards the start of the chapter. */
internal fun volumeKeyDistance(amount: Int, height: Int, forward: Boolean): Int? {
    val distance = (height * (volumeKeyShare(amount) ?: return null)).roundToInt()
    return if (forward) distance else -distance
}

/** Whether the distance does anything: the keys have to scroll, and only the web view has pages to turn instead. */
internal fun volumeKeyScrollApplies(volumeKeys: Boolean, renderingMode: String, paged: Boolean): Boolean =
    volumeKeys && !(renderingMode == "webview" && paged)

internal fun NestedScrollView.scrollByVolumeKey(amount: Int, forward: Boolean) {
    val distance = volumeKeyDistance(amount, height, forward)
    if (distance == null) {
        pageScroll(if (forward) View.FOCUS_DOWN else View.FOCUS_UP)
    } else {
        smoothScrollBy(0, distance)
    }
}
