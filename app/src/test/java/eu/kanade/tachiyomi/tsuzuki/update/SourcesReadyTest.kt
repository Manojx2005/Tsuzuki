package eu.kanade.tachiyomi.tsuzuki.update

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class SourcesReadyTest {

    @Test
    fun `returns at once when sources are already loaded`() = runTest {
        assertTrue(awaitSourcesReady(MutableStateFlow(true)))
        assertEquals(0L, currentTime)
    }

    @Test
    fun `waits for loading to finish, then goes on`() = runTest {
        val initialized = MutableStateFlow(false)
        val ready = async { awaitSourcesReady(initialized, 30.seconds) }
        advanceTimeBy(5_000)
        assertFalse(ready.isCompleted)
        initialized.value = true
        assertTrue(ready.await())
        assertEquals(5_000L, currentTime)
    }

    @Test
    fun `gives up after the time limit so one broken extension cannot hold the update`() = runTest {
        assertFalse(awaitSourcesReady(MutableStateFlow(false), 30.seconds))
        assertEquals(30_000L, currentTime)
    }

    @Test
    fun `a source that is not installed is answered at once when everything has loaded`() = runTest {
        assertNull(findUntilLoaded(MutableStateFlow(true), MutableStateFlow(emptyList<Long>())) { null as Long? })
        assertEquals(0L, currentTime)
    }

    @Test
    fun `a source that loads late is found as soon as it is there`() = runTest {
        val sources = MutableStateFlow(emptyList<Long>())
        val found = async { findUntilLoaded(MutableStateFlow(false), sources) { sources.value.find { it == 7L } } }
        advanceTimeBy(2_000)
        assertFalse(found.isCompleted)
        sources.value = listOf(7L)
        assertEquals(7L, found.await())
        assertEquals(2_000L, currentTime)
    }

    @Test
    fun `the wait ends when loading does`() = runTest {
        val initialized = MutableStateFlow(false)
        val found = async { findUntilLoaded(initialized, MutableStateFlow(emptyList<Long>())) { null as Long? } }
        advanceTimeBy(1_000)
        initialized.value = true
        assertNull(found.await())
        assertEquals(1_000L, currentTime)
    }

    @Test
    fun `loading that never ends is not waited for longer than the limit`() = runTest {
        assertNull(findUntilLoaded(MutableStateFlow(false), MutableStateFlow(emptyList<Long>())) { null as Long? })
        assertEquals(5_000L, currentTime)
    }
}
