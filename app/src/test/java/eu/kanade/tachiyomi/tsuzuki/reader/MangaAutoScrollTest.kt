package eu.kanade.tachiyomi.tsuzuki.reader

import android.view.View
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class MangaAutoScrollTest {

    @Test
    fun `a screen passes in the chosen time, also when a frame moves less than a pixel`() {
        val pixels = WholePixels()
        // 30 seconds at 120 Hz: 0.65 pixels a frame
        val moved = (1..3600).sumOf { pixels.take(stripDistance(2340, 1f, 1000f / 120, seconds = 30)) }
        moved.toFloat() shouldBe (2340f plusOrMinus 2f)
    }

    @Test
    fun `zooming in or out doesn't change how fast the picture goes over the screen`() {
        stripDistance(2000, 2f, 100f, 10) * 2f shouldBe stripDistance(2000, 1f, 100f, 10)
        stripDistance(2000, 0.5f, 100f, 10) * 0.5f shouldBe stripDistance(2000, 1f, 100f, 10)
    }

    @Test
    fun `the time for a page starts when its picture is there`() {
        val timer = PageTurnTimer(1000)
        timer.isDue(5000f, isLoaded = false, canTurn = true) shouldBe false
        timer.isDue(600f, isLoaded = true, canTurn = true) shouldBe false
        timer.isDue(600f, isLoaded = true, canTurn = true) shouldBe true
        timer.isDue(600f, isLoaded = true, canTurn = true) shouldBe false
    }

    @Test
    fun `at the end of a chapter the page turns as soon as the next one is loaded`() {
        val timer = PageTurnTimer(1000)
        timer.isDue(1500f, isLoaded = true, canTurn = false) shouldBe false
        timer.isDue(16f, isLoaded = true, canTurn = true) shouldBe true
    }

    @Test
    fun `it gives up only after one long wait`() {
        val limit = WaitLimit(1000)
        limit.goesOn(900f, isWaiting = true) shouldBe true
        limit.goesOn(16f, isWaiting = false) shouldBe true
        limit.goesOn(900f, isWaiting = true) shouldBe true
        limit.goesOn(100f, isWaiting = true) shouldBe false
    }

    @Test
    fun `the speed stays within its limits`() {
        changedAutoScrollSeconds(8, faster = true) shouldBe 7
        changedAutoScrollSeconds(8, faster = false) shouldBe 9
        changedAutoScrollSeconds(1, faster = true) shouldBe 1
        changedAutoScrollSeconds(30, faster = false) shouldBe 30
    }

    @Test
    fun `a held key scrolls the whole distance it was given`() {
        val eased = EasedDistance()
        repeat(20) { eased.add(heldKeyDistance(2000, forward = true)) }
        val frames = generateSequence(eased::next).toList()
        // 20 repeats of 50 ms are a second, a fifth of the time for a screen
        frames.sum().toFloat() shouldBe (400f plusOrMinus 1f)
        (frames.size > 5) shouldBe true
    }

    @Test
    fun `the other key turns round at once`() {
        val eased = EasedDistance()
        eased.add(500f)
        eased.add(-100f)
        generateSequence(eased::next).sum() shouldBe -100
    }

    @Test
    fun `a short press does what it did, a held key doesn't press`() {
        val frames = ArrayDeque<Runnable>()
        val host = mockk<View> {
            every { postOnAnimation(any()) } answers { frames += firstArg<Runnable>() }
            every { isAttachedToWindow } returns true
        }
        var pressed = 0
        var moved = 0
        val key = HeldKeyScroll(host, screenHeight = 2000, stopScroll = {}, scrollBy = { moved += it })
        val press = {
            pressed++
            Unit
        }

        key.onKey(isUp = false, repeatCount = 0, forward = true, press = press)
        key.onKey(isUp = true, repeatCount = 0, forward = true, press = press)
        pressed shouldBe 1
        moved shouldBe 0

        key.onKey(isUp = false, repeatCount = 0, forward = true, press = press)
        for (repeat in 1..10) key.onKey(isUp = false, repeatCount = repeat, forward = true, press = press)
        key.onKey(isUp = true, repeatCount = 0, forward = true, press = press)
        while (frames.isNotEmpty()) frames.removeFirst().run()
        pressed shouldBe 1
        moved shouldBe 200

        // The next short press works again
        key.onKey(isUp = false, repeatCount = 0, forward = true, press = press)
        key.onKey(isUp = true, repeatCount = 0, forward = true, press = press)
        pressed shouldBe 2
    }
}
