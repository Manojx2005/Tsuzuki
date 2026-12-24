package eu.kanade.tachiyomi.tsuzuki.reader

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.pow

/**
 * Ctrl and the mouse wheel zoom the manga reader, eased over a few frames so a notch doesn't jump. One step per frame,
 * because the page view takes a new scale only when it draws.
 */
internal class MangaWheelZoom(private val host: View) {
    private var pending = 1f
    private var focusX = 0f
    private var focusY = 0f
    private var zoomBy: ((factor: Float, x: Float, y: Float) -> Unit)? = null

    private val step = object : Runnable {
        override fun run() {
            val now = wheelZoomStep(pending)
            pending /= now
            if (host.isAttachedToWindow) zoomBy?.invoke(now, focusX, focusY) else pending = 1f
            if (pending == 1f) zoomBy = null else host.postOnAnimation(this)
        }
    }

    /**
     * Zooms [target] through [zoomBy] for an [event] that [isZoomWheel], around the pointer in the target's own pixels.
     */
    fun turn(event: MotionEvent, target: View, zoomBy: (factor: Float, x: Float, y: Float) -> Unit) {
        val notches = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
        if (notches == 0f) return
        val origin = IntArray(2).also(target::getLocationInWindow)
        focusX = event.x - origin[0]
        focusY = event.y - origin[1]
        pending *= WHEEL_ZOOM_PER_NOTCH.pow(notches)
        if (this.zoomBy == null) host.postOnAnimation(step)
        this.zoomBy = zoomBy
    }
}

/** Whether this is the mouse wheel turned with Ctrl held. */
internal val MotionEvent.isZoomWheel get() = isZoomWheel(source, actionMasked, metaState)

internal fun isZoomWheel(source: Int, action: Int, metaState: Int): Boolean =
    source and InputDevice.SOURCE_CLASS_POINTER != 0 &&
        action == MotionEvent.ACTION_SCROLL &&
        metaState and KeyEvent.META_CTRL_ON != 0

/** The part of the [pending] zoom to do in this frame: about a third, or all of it once too little is left to see. */
internal fun wheelZoomStep(pending: Float): Float =
    if (abs(pending - 1f) < 0.001f) pending else pending.pow(0.35f)

/**
 * How far a view has to be moved from its place, along one axis, so that the content under [point] stays there when the
 * view is scaled by [factor] around its [centre]. [offset] is how far it is moved now.
 */
internal fun offsetKeepingPoint(offset: Float, point: Float, centre: Float, factor: Float): Float =
    point - centre - factor * (point - centre - offset)

private const val WHEEL_ZOOM_PER_NOTCH = 1.25f
