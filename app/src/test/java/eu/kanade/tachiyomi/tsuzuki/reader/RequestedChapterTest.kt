package eu.kanade.tachiyomi.tsuzuki.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RequestedChapterTest {

    @Test
    fun `a chapter left out by the filter is added, and only that one`() {
        listOf(1L, 2L).withRequested(4L, { it }) { listOf(1L, 2L, 3L, 4L) } shouldBe listOf(1L, 2L, 4L)
    }

    @Test
    fun `the whole list isn't read when the chapter is there`() {
        listOf(1L, 2L).withRequested(2L, { it }) { error("not needed") } shouldBe listOf(1L, 2L)
    }

    @Test
    fun `a chapter that doesn't exist stays missing`() {
        listOf(1L).withRequested(9L, { it }) { listOf(1L, 2L) } shouldBe listOf(1L)
    }
}
