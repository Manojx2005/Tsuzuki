package eu.kanade.presentation.tsuzuki.browse

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.source.model.Filter
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FilterGroupSearchTest {
    private class Tri(name: String, state: Int = STATE_IGNORE) : Filter.TriState(name, state)
    private class AnimeTri(name: String, state: Int = STATE_IGNORE) : AnimeFilter.TriState(name, state)
    private class Pick(name: String) : Filter.Select<String>(name, arrayOf("Any", "One"))
    private class Words(name: String, state: String = "") : Filter.Text(name, state)
    private class Box(vararg inside: Filter<*>) : Filter.Group<Filter<*>>("More", inside.toList())

    private fun books(query: String, vararg filters: Filter<*>) =
        filtersMatching(filters.toList(), query, { it.name }, { it.isSet() })

    @Test
    fun `books and anime find the same names and keep what is set`() {
        books(" act ", Tri("Action"), Tri("Drama"), Tri("Horror", Filter.TriState.STATE_EXCLUDE), Tri("Fact"))
            .map { it.index } shouldBe listOf(0, 2, 3)
        val anime = listOf(
            AnimeTri("Action"),
            AnimeTri("Drama"),
            AnimeTri("Horror", AnimeFilter.TriState.STATE_EXCLUDE),
            AnimeTri("Fact"),
        )
        filtersMatching(anime, " act ", { it.name }, { it.isSet() }).map { it.index } shouldBe listOf(0, 2, 3)
    }

    @Test
    fun `no text shows everything`() {
        books("  ", Tri("Action"), Filter.Header("Genres"), Filter.Separator()).size shouldBe 3
    }

    @Test
    fun `headings make room for results and choices stay`() {
        books("drama", Filter.Header("Genres"), Filter.Separator(), Tri("Drama"), Pick("Year"))
            .map { it.value.name } shouldBe listOf("Drama", "Year")
    }

    @Test
    fun `searching changes no filter`() {
        val filters = arrayOf<Filter<*>>(Tri("Action"), Tri("Drama", Filter.TriState.STATE_INCLUDE), Words("Author"))
        books("zzz", *filters).map { it.value.name } shouldBe listOf("Drama")
        filters.map { it.state } shouldBe listOf(0, Filter.TriState.STATE_INCLUDE, "")
    }

    @Test
    fun `a nested group counts as set when something in it is`() {
        Box(Tri("Action"), Words("Author")).isSet() shouldBe false
        Box(Tri("Action"), Words("Author", "Ishiguro")).isSet() shouldBe true
    }
}
