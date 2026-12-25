package eu.kanade.tachiyomi.ui.reader.viewer.text.shared

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TtsHandoffStateTest {

    @Test
    fun `Idle classification flags`() {
        val s: TtsHandoffState<String> = TtsHandoffState.Idle
        assertTrue(s.isIdle)
        assertFalse(s.isPreFetching)
        assertNull(s.cachedOrNull)
    }

    @Test
    fun `PreFetching classification flags`() {
        val s: TtsHandoffState<String> = TtsHandoffState.PreFetching(anchorChapterId = 7L)
        assertFalse(s.isIdle)
        assertTrue(s.isPreFetching)
        assertNull(s.cachedOrNull)
    }

    @Test
    fun `Cached exposes payload and clears other flags`() {
        val payload = "ready"
        val s: TtsHandoffState<String> = TtsHandoffState.Cached(payload)
        assertFalse(s.isIdle)
        assertFalse(s.isPreFetching)
        assertEquals(payload, s.cachedOrNull)
    }

    @Test
    fun `PreFetching can carry null anchor`() {
        val s: TtsHandoffState<String> = TtsHandoffState.PreFetching(anchorChapterId = null)
        assertTrue(s.isPreFetching)
    }

    @Test
    fun `Cached payload type matches generic`() {
        val s: TtsHandoffState<Int> = TtsHandoffState.Cached(payload = 42)
        // Generic resolution returns the declared payload type, not Any.
        val payload: Int? = s.cachedOrNull
        assertEquals(42, payload)
    }

    @Test
    fun `a finished prefetch leaves its chapter only while it is still the current one`() {
        val own = TtsHandoffState.PreFetching(anchorChapterId = 7L)
        val running: TtsHandoffState<String> = own
        assertEquals("next", running.afterPrefetch(own, "next").cachedOrNull)
        assertTrue(running.afterPrefetch(own, null).isIdle)

        // Listening stopped meanwhile.
        val stopped: TtsHandoffState<String> = TtsHandoffState.Idle
        assertTrue(stopped.afterPrefetch(own, "next").isIdle)

        // Stopped and started again: a second prefetch runs, even from the same chapter.
        val second: TtsHandoffState<String> = TtsHandoffState.PreFetching(anchorChapterId = 7L)
        assertTrue(second.afterPrefetch(own, "next") === second)
        assertTrue(second.afterPrefetch(own, null) === second)

        // The second one already has its chapter.
        val cached: TtsHandoffState<String> = TtsHandoffState.Cached("other")
        assertEquals("other", cached.afterPrefetch(own, null).cachedOrNull)
    }
}
