package mihon.feature.migration.list.search

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SmartSearchTitlesTest {

    private class Engine : BaseSmartSearchEngine<String>() {
        override fun getTitle(result: String) = result
        suspend fun regular(titles: List<String>, search: SearchAction<String>) = regularSearch(search, titles)
        suspend fun deep(titles: List<String>, search: SearchAction<String>) = deepSearch(search, titles)
    }

    @Test
    fun `a result under another title of the book is chosen`() = runTest {
        val titles = listOf("Shingeki no Kyojin", "Attack on Titan")

        Engine().regular(titles) { listOf("Shin Kyouryuu", "Attack on Titan") } shouldBe "Attack on Titan"
    }

    @Test
    fun `the deep search also asks for the other titles`() = runTest {
        val titles = listOf("Shingeki no Kyojin", "Attack on Titan")

        Engine().deep(titles) { query ->
            if (query == "Attack on Titan") listOf("Attack on Titan", "Attack on Moe") else emptyList()
        } shouldBe "Attack on Titan"
    }
}
