package eu.kanade.tachiyomi.tsuzuki.search

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExternalSearchTest {

    @Test
    fun `an extension with one kind decides, whatever the action says`() {
        assertEquals(ExternalSearchTarget("ext", true), externalSearchTarget("ext", listOf(true, true), false))
        assertEquals(ExternalSearchTarget("ext", false), externalSearchTarget("ext", listOf(false), true))
    }

    @Test
    fun `an extension with both kinds leaves it to the action`() {
        assertEquals(ExternalSearchTarget("ext", true), externalSearchTarget("ext", listOf(true, false), true))
        assertEquals(ExternalSearchTarget("ext", false), externalSearchTarget("ext", listOf(true, false), false))
    }

    @Test
    fun `an unknown package searches everything instead of nothing`() {
        assertEquals(ExternalSearchTarget(null, true), externalSearchTarget("gone", emptyList(), true))
        assertEquals(ExternalSearchTarget(null, false), externalSearchTarget("gone", emptyList(), false))
    }
}
