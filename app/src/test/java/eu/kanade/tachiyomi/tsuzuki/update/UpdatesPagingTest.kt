package eu.kanade.tachiyomi.tsuzuki.update

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class UpdatesPagingTest {

    @Test
    fun `a page that the filter empties loads the next one`() {
        needsNextUpdatesPage(emptyList(), grouped = false, hasMore = true) shouldBe true
        needsNextUpdatesPage(emptyList(), grouped = false, hasMore = false) shouldBe false
    }

    @Test
    fun `a filled list waits for a scroll`() {
        needsNextUpdatesPage(List(50) { 1L }, grouped = false, hasMore = true) shouldBe false
    }

    @Test
    fun `a list grouped by book counts books, not chapters`() {
        needsNextUpdatesPage(List(50) { 1L }, grouped = true, hasMore = true) shouldBe true
        needsNextUpdatesPage(List(50) { it.toLong() }, grouped = true, hasMore = true) shouldBe false
    }

    @Test
    fun `nothing older than the moment the list was cleared is loaded`() {
        hasMoreUpdates(loaded = 50, limit = 50, oldestFetch = 900, clearedAt = 1_000) shouldBe false
        hasMoreUpdates(loaded = 50, limit = 50, oldestFetch = 1_100, clearedAt = 1_000) shouldBe true
        hasMoreUpdates(loaded = 20, limit = 50, oldestFetch = 1_100, clearedAt = 0) shouldBe false
        hasMoreUpdates(loaded = 0, limit = 50, oldestFetch = null, clearedAt = 0) shouldBe false
    }
}
