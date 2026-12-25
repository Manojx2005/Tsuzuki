package eu.kanade.tachiyomi.tsuzuki.reader

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import androidx.core.widget.NestedScrollView

/**
 * Keeps the page where the reader left it, where [NestedScrollView] alone would move it.
 *
 * - The text gets another width: the phone was turned, a foldable opened, or the window resized. The same scroll
 *   position then shows other lines, often the end of the chapter, which must not count as reading. [onNewWidth] runs
 *   while the old lines can still be asked for, and returns what puts the page back; that gets the layout to run.
 * - A tap: selectable text takes the focus, and the page would jump to the start of the text that was tapped.
 */
internal open class NovelScrollView(
    context: Context,
    private val onNewWidth: () -> ((layout: () -> Unit) -> Unit)?,
) : NestedScrollView(context) {

    private var putBack: ((layout: () -> Unit) -> Unit)? = null
    private var asked = false
    private var stayPut = false

    // This view hears of it before the text in it does, which drops its lines right then.
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        askForPlace()
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (MeasureSpec.getSize(widthMeasureSpec) != measuredWidth) askForPlace()
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /** Several measure passes, with other widths, can come before one layout. Only the first sees the old lines. */
    private fun askForPlace() {
        if (asked || !isLaidOut) return
        asked = true
        putBack = onNewWidth()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val putBack = putBack
        this.putBack = null
        asked = false
        val layout = { super.onLayout(changed, l, t, r, b) }
        if (putBack == null) return layout()
        putBack(layout)
        // Selectable text with new lines asks for its cursor, where it was tapped last, just before it is drawn.
        stayPut = true
        post { stayPut = false }
    }

    override fun requestChildFocus(child: View, focused: View) {
        val before = stayPut
        stayPut = before || isInTouchMode
        super.requestChildFocus(child, focused)
        stayPut = before
    }

    /** How far to scroll for the focus or the cursor. Dragging a selection and moving with a keyboard need it. */
    override fun computeScrollDeltaToGetChildRectOnScreen(rect: Rect): Int =
        if (stayPut) 0 else super.computeScrollDeltaToGetChildRectOnScreen(rect)
}

/** Stops a fling or a smooth scroll. Needs the text still attached: without children the view ignores the touch. */
internal fun NestedScrollView.stopMoving() {
    for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL)) {
        val event = MotionEvent.obtain(0L, 0L, action, 0f, 0f, 0)
        onTouchEvent(event)
        event.recycle()
    }
}
