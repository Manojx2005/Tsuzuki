package eu.kanade.tachiyomi.tsuzuki.reader

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MangaWheelZoomTest {
    @Test
    fun `only a wheel with Ctrl held zooms`() {
        val mouse = InputDevice.SOURCE_MOUSE
        val ctrl = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        assertTrue(isZoomWheel(mouse, MotionEvent.ACTION_SCROLL, ctrl))
        assertFalse(isZoomWheel(mouse, MotionEvent.ACTION_SCROLL, 0))
        assertFalse(isZoomWheel(mouse, MotionEvent.ACTION_SCROLL, KeyEvent.META_SHIFT_ON))
        assertFalse(isZoomWheel(mouse, MotionEvent.ACTION_HOVER_MOVE, ctrl))
        assertFalse(isZoomWheel(InputDevice.SOURCE_JOYSTICK, MotionEvent.ACTION_SCROLL, ctrl))
    }

    @Test
    fun `the steps of a notch end soon and add up to it`() {
        listOf(1.25f, 1 / 1.25f, 1.25f * 1.25f * 1.25f, 1.002f).forEach { notch ->
            var pending = notch
            var zoomed = 1f
            var frames = 0
            while (pending != 1f) {
                val step = wheelZoomStep(pending)
                pending /= step
                zoomed *= step
                frames++
            }
            assertEquals(notch, zoomed, 0.0001f)
            assertTrue(frames < 20, "$notch took $frames frames")
        }
    }

    @Test
    fun `what is under the pointer stays there`() {
        val centre = 500f
        val pointer = 800f
        fun shown(content: Float, scale: Float, offset: Float) = centre + offset + scale * (content - centre)

        // As a double tap does from the unzoomed page: (centre - pointer) * (scale - 1)
        val first = offsetKeepingPoint(0f, pointer, centre, 2f)
        assertEquals(-300f, first)
        assertEquals(pointer, shown(pointer, 2f, first), 0.01f)

        // Another pointer place, from the zoomed and moved page
        val content = centre + (300f - centre - first) / 2f
        val second = offsetKeepingPoint(first, 300f, centre, 1.25f)
        assertEquals(300f, shown(content, 2.5f, second), 0.01f)
    }
}
