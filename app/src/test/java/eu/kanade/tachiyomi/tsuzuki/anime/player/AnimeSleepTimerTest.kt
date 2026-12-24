package eu.kanade.tachiyomi.tsuzuki.anime.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AnimeSleepTimerTest {
    @Test
    fun `a timed one counts down in whole seconds and stops at zero`() {
        val timer = animeSleepAfter(15, now = 5_000)
        assertEquals(900, timer.secondsLeft(5_000))
        assertEquals(900, timer.secondsLeft(5_001))
        assertEquals(1, timer.secondsLeft(904_999))
        assertEquals(0, timer.secondsLeft(905_000))
        assertEquals(0, timer.secondsLeft(999_999))
    }

    @Test
    fun `end of episode has no countdown and always stops there`() {
        assertNull(AnimeSleepTimer.EndOfEpisode.secondsLeft(0))
        assertTrue(AnimeSleepTimer.EndOfEpisode.stopsAtEpisodeEnd(0))
    }

    @Test
    fun `a running timer lets the next episode start until its time is up`() {
        val none: AnimeSleepTimer? = null
        assertFalse(none.stopsAtEpisodeEnd(0))
        val timer = animeSleepAfter(30, now = 0)
        assertFalse(timer.stopsAtEpisodeEnd(29 * 60_000L))
        assertTrue(timer.stopsAtEpisodeEnd(30 * 60_000L))
    }
}
