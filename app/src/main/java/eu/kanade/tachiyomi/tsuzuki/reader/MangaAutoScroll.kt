package eu.kanade.tachiyomi.tsuzuki.reader

import android.view.Choreographer
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.PagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import kotlin.math.abs

/**
 * Scrolls a long strip, or turns the pages, by itself. It runs until something stops it: a touch, a key, the menu, the
 * reader going to the background or the end of the last chapter. The screen stays on meanwhile.
 *
 * @param host a view of the reader, which holds the screen on.
 * @param isPageLoaded whether the page on screen shows its picture. The time for a page starts then.
 */
internal class MangaAutoScroll(
    private val host: View,
    private val viewer: () -> Viewer?,
    private val isPageLoaded: () -> Boolean,
) {
    private val choreographer = Choreographer.getInstance()
    private var run: Run? = null
    private var isSwallowing = false

    private class Run(val seconds: Int) {
        val pixels = WholePixels()
        val page = PageTurnTimer(seconds * 1000L)
        val waiting = WaitLimit(MAX_WAIT_MILLIS)
        var lastFrameNanos = 0L
    }

    private val onFrame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val run = run ?: return
            val elapsed = if (run.lastFrameNanos == 0L) 0f else (frameTimeNanos - run.lastFrameNanos) / 1_000_000f
            run.lastFrameNanos = frameTimeNanos
            // After a hang the strip goes on from where it was instead of jumping ahead
            if (!advance(run, elapsed.coerceIn(0f, MAX_FRAME_MILLIS))) stop()
            if (this@MangaAutoScroll.run === run) choreographer.postFrameCallback(this)
        }
    }

    fun start(seconds: Int) {
        stop()
        run = Run(seconds.coerceIn(AUTO_SCROLL_SECONDS))
        host.keepScreenOn = true
        choreographer.postFrameCallback(onFrame)
    }

    fun stop() {
        if (run == null) return
        run = null
        choreographer.removeFrameCallback(onFrame)
        host.keepScreenOn = false
    }

    /** Whether this touch only stops the scrolling. The whole gesture is taken, so it doesn't also turn a page. */
    fun takesTouch(action: Int): Boolean {
        if (action == MotionEvent.ACTION_DOWN) {
            isSwallowing = run != null
            stop()
        }
        val taken = isSwallowing
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) isSwallowing = false
        return taken
    }

    /** Stops for a key the reader reacts to. [handled] is whether the viewer took it. */
    fun onKey(keyCode: Int, handled: Boolean) {
        if (handled || keyCode == KeyEvent.KEYCODE_N || keyCode == KeyEvent.KEYCODE_P) stop()
    }

    /** False once it has waited too long for a chapter or picture that doesn't come. */
    private fun advance(run: Run, elapsed: Float): Boolean = when (val viewer = viewer()) {
        is WebtoonViewer -> {
            val recycler = viewer.recycler
            val distance = stripDistance(recycler.originalHeight, recycler.scaleY, elapsed, run.seconds)
            run.pixels.take(distance).let { if (it != 0) recycler.scrollBy(0, it) }
            run.waiting.goesOn(elapsed, isWaiting = !recycler.canScrollVertically(1))
        }
        is PagerViewer -> {
            val pager = viewer.pager
            val last = if (viewer is R2LPagerViewer) 0 else (pager.adapter?.count ?: 0) - 1
            val isLoaded = isPageLoaded()
            val isAtEnd = pager.currentItem == last
            // Asked even at the end, where it moves on as soon as the next chapter is there
            if (run.page.isDue(elapsed, isLoaded, canTurn = !isAtEnd)) viewer.moveToNext()
            run.waiting.goesOn(elapsed, isWaiting = isAtEnd || !isLoaded)
        }
        else -> false
    }
}

/** How many seconds a screen of a long strip, or a page, is given. */
internal val AUTO_SCROLL_SECONDS = 1..30

/** The seconds after a tap on "faster" (less time for a screen) or "slower". */
internal fun changedAutoScrollSeconds(seconds: Int, faster: Boolean): Int =
    (seconds + if (faster) -1 else 1).coerceIn(AUTO_SCROLL_SECONDS)

/**
 * How far a strip goes in [elapsedMillis], in its own pixels: a [screenHeight] in [seconds], however far it is zoomed
 * in or out.
 */
internal fun stripDistance(screenHeight: Int, scale: Float, elapsedMillis: Float, seconds: Int): Float =
    screenHeight / scale * elapsedMillis / (seconds * 1000f)

/** Views move by whole pixels. Keeps the rest for the next time, or a slow scroll would never move at all. */
internal class WholePixels {
    private var rest = 0f

    fun take(distance: Float): Int {
        rest += distance
        return rest.toInt().also { rest -= it }
    }
}

/** Says when to turn the page: [millis] after its picture is there. */
internal class PageTurnTimer(private val millis: Long) {
    private var shown = 0f

    fun isDue(elapsedMillis: Float, isLoaded: Boolean, canTurn: Boolean): Boolean {
        shown = if (isLoaded) shown + elapsedMillis else 0f
        if (shown < millis || !canTurn) return false
        shown = 0f
        return true
    }
}

/** Gives up after [millis] of waiting in one go, so a picture that fails doesn't keep the screen on all night. */
internal class WaitLimit(private val millis: Long) {
    private var waited = 0f

    fun goesOn(elapsedMillis: Float, isWaiting: Boolean): Boolean {
        waited = if (isWaiting) waited + elapsedMillis else 0f
        return waited < millis
    }
}

/**
 * Scrolls a long strip while a key is held. A short press does what it always did.
 *
 * @param scrollBy moves the strip by whole pixels.
 */
internal class HeldKeyScroll(
    private val host: View,
    private val screenHeight: Int,
    private val stopScroll: () -> Unit,
    private val scrollBy: (Int) -> Unit,
) {
    private val easing = EasedDistance()
    private var isHeld = false
    private var isMoving = false

    private val step = object : Runnable {
        override fun run() {
            val pixels = easing.next()
            isMoving = pixels != null && host.isAttachedToWindow
            if (pixels == null || !isMoving) return
            if (pixels != 0) scrollBy(pixels)
            host.postOnAnimation(this)
        }
    }

    /**
     * @param forward which way the key scrolls.
     * @param press what a short press does, called when the key comes up.
     */
    fun onKey(event: KeyEvent, forward: Boolean, press: () -> Unit) =
        onKey(event.action == KeyEvent.ACTION_UP, event.repeatCount, forward, press)

    internal fun onKey(isUp: Boolean, repeatCount: Int, forward: Boolean, press: () -> Unit) {
        when {
            isUp -> {
                if (!isHeld) press()
                isHeld = false
            }
            repeatCount == 0 -> isHeld = false
            else -> {
                if (!isHeld) stopScroll()
                isHeld = true
                easing.add(heldKeyDistance(screenHeight, forward))
                if (!isMoving) {
                    isMoving = true
                    host.postOnAnimation(step)
                }
            }
        }
    }
}

/** What each repeat of a held key adds: a screen takes five seconds. */
internal fun heldKeyDistance(screenHeight: Int, forward: Boolean): Float =
    screenHeight * KEY_REPEAT_MILLIS / HELD_KEY_SCREEN_MILLIS * if (forward) 1 else -1

/** Spreads a distance over the next frames, about a third of what is left in each. */
internal class EasedDistance {
    private val pixels = WholePixels()
    private var left = 0f

    fun add(distance: Float) {
        // The other way: what is left of the old one would only hold it back
        left = if (left * distance < 0) distance else left + distance
    }

    /** The whole pixels for this frame, or null when it is done. */
    fun next(): Int? {
        if (left == 0f) return null
        val now = if (abs(left) < 0.5f) left else left * 0.35f
        left -= now
        return pixels.take(now)
    }
}

private const val MAX_FRAME_MILLIS = 100f
private const val MAX_WAIT_MILLIS = 60_000L
private const val HELD_KEY_SCREEN_MILLIS = 5000f

/** ViewConfiguration.getKeyRepeatDelay(). */
private const val KEY_REPEAT_MILLIS = 50f
