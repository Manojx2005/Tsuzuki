package eu.kanade.presentation.tsuzuki.browse

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class BrowsePreviewTest {
    private val first = PreviewKey(BrowseMedia.NOVELS, 1, false)
    private val second = PreviewKey(BrowseMedia.NOVELS, 2, false)
    private fun item(id: Long) = CatalogueItem(id, "Item $id", null, false)

    @Test
    fun `chips keep unique pins first and make room for the selected source`() {
        val sources = (1L..13L).map { BrowseCatalogue(it, "Source $it", it <= 10, local = it == 13L) }
        val chips = browseChipSources(sources, lastSource = 11, selectedSource = 12)

        chips.map { it.id } shouldBe ((1L..9L).toList() + 12L)
    }

    @Test
    fun `only the requested catalogue loads and its last answer survives chip switches`() = runTest {
        val cache = BrowsePreviewCache()
        val calls = mutableListOf<Long>()
        suspend fun request(key: PreviewKey, disabled: Boolean = false) {
            cache.load(key, { disabled }) {
                calls += key.sourceId
                CataloguePage(listOf(item(key.sourceId)), null)
            }
        }

        request(first)
        request(second)
        request(first)
        request(first.copy(latest = true), disabled = true)

        calls shouldBe listOf(1L, 2L)
        cache.entries.value.getValue(first).page?.items shouldBe listOf(item(1))
        cache.entries.value.getValue(second).page?.items shouldBe listOf(item(2))
    }

    @Test
    fun `cancelled loads can be restarted and failed pages preserve available books`() = runTest {
        val cache = BrowsePreviewCache()
        val started = CompletableDeferred<Unit>()
        val pending = launch {
            cache.load(first, { false }) {
                started.complete(Unit)
                CompletableDeferred<CataloguePage>().await()
            }
        }
        started.await()
        pending.cancelAndJoin()
        cache.load(first, { false }) { CataloguePage(listOf(item(1)), 2) }
        cache.load(first, { false }, next = true) { error("Page failed") }

        cache.entries.value.getValue(first).page?.items shouldBe listOf(item(1))
        cache.entries.value.getValue(first).error?.message shouldBe "Page failed"
        cache.load(first, { false }, next = true, retry = true) { page ->
            page shouldBe 2
            CataloguePage(listOf(item(1), item(2)), 3)
        }
        cache.entries.value.getValue(first).page shouldBe CataloguePage(listOf(item(1), item(2)), 3)
    }
}
