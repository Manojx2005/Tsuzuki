package eu.kanade.tachiyomi.tsuzuki.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class VolumeKeyScrollTest {

    @Test
    fun `default leaves the distance to the view`() {
        volumeKeyShare(0) shouldBe null
        volumeKeyShare(-1) shouldBe null
        volumeKeyDistance(0, height = 2000, forward = true) shouldBe null
        volumeKeyDistance(0, height = 2000, forward = false) shouldBe null
    }

    @Test
    fun `steps are tenths of the screen, never more than all of it`() {
        VOLUME_KEY_SCROLL_RANGE.map { volumeKeyShare(it) } shouldBe
            listOf(null, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 1.0)
        volumeKeyShare(99) shouldBe 1.0
    }

    @Test
    fun `volume down goes on and volume up goes back by the same distance`() {
        volumeKeyDistance(1, height = 2004, forward = true) shouldBe 200
        volumeKeyDistance(1, height = 2004, forward = false) shouldBe -200
        volumeKeyDistance(10, height = 2004, forward = true) shouldBe 2004
        volumeKeyDistance(10, height = 2004, forward = false) shouldBe -2004
    }

    @Test
    fun `paged mode turns one page whatever the setting`() {
        VOLUME_KEY_SCROLL_RANGE.forEach { volumeKeyShare(it, paged = true) shouldBe null }
    }

    @Test
    fun `the setting shows only where it does something`() {
        volumeKeyScrollApplies(volumeKeys = true, renderingMode = "default", paged = false) shouldBe true
        volumeKeyScrollApplies(volumeKeys = true, renderingMode = "webview", paged = false) shouldBe true
        volumeKeyScrollApplies(volumeKeys = true, renderingMode = "webview", paged = true) shouldBe false
        volumeKeyScrollApplies(volumeKeys = false, renderingMode = "default", paged = false) shouldBe false
        // The text view has no pages, so a saved paged mode changes nothing there.
        volumeKeyScrollApplies(volumeKeys = true, renderingMode = "default", paged = true) shouldBe true
    }
}
