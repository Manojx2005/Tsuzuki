package eu.kanade.tachiyomi.tsuzuki.anime.ui

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AnimeFilterPresetsTest {
    private class Check(name: String) : AnimeFilter.CheckBox(name)
    private class Tri(name: String) : AnimeFilter.TriState(name)
    private class Words(name: String) : AnimeFilter.Text(name)
    private class Pick(name: String, vararg options: String) : AnimeFilter.Select<String>(name, arrayOf(*options))
    private class Order(vararg options: String) : AnimeFilter.Sort("Order", arrayOf(*options))
    private class Genres(vararg genres: Tri) : AnimeFilter.Group<Tri>("Genres", genres.toList())

    private fun filters(vararg years: String = arrayOf("Any", "2024", "2025")) = AnimeFilterList(
        AnimeFilter.Header("Search"),
        Check("Dubbed"),
        Words("Studio"),
        Pick("Year", *years),
        Order("Name", "Date"),
        Genres(Tri("Action"), Tri("Drama")),
    )

    @Test
    fun `a preset gives every value back`() {
        val picked = filters()
        (picked[1] as Check).state = true
        (picked[2] as Words).state = "Studio \"A\""
        (picked[3] as Pick).state = 2
        (picked[4] as Order).state = AnimeFilter.Sort.Selection(1, ascending = false)
        (picked[5] as Genres).state[1].state = AnimeFilter.TriState.STATE_EXCLUDE

        val fresh = filters()
        applyAnimeFilterPreset(fresh, encodeAnimeFilters(picked))

        (fresh[1] as Check).state shouldBe true
        (fresh[2] as Words).state shouldBe "Studio \"A\""
        (fresh[3] as Pick).state shouldBe 2
        (fresh[4] as Order).state shouldBe AnimeFilter.Sort.Selection(1, ascending = false)
        (fresh[5] as Genres).state.map { it.state } shouldBe listOf(0, AnimeFilter.TriState.STATE_EXCLUDE)
    }

    @Test
    fun `a choice follows its label and a removed one keeps the default`() {
        val picked = filters()
        (picked[3] as Pick).state = 1
        val preset = encodeAnimeFilters(picked)

        val reordered = filters("Any", "2026", "2025", "2024")
        applyAnimeFilterPreset(reordered, preset)
        (reordered[3] as Pick).state shouldBe 3

        val without = filters("Any", "2026")
        applyAnimeFilterPreset(without, preset)
        (without[3] as Pick).state shouldBe 0
    }

    @Test
    fun `broken presets change nothing`() {
        val fresh = filters()
        listOf("", "not json", "{}", "[1, null, {\"index\": 1}]").forEach { applyAnimeFilterPreset(fresh, it) }
        (fresh[1] as Check).state shouldBe false
        (fresh[4] as Order).state shouldBe null
    }
}
