package eu.kanade.domain.source.interactor

import eu.kanade.domain.source.model.FilterPreset
import eu.kanade.domain.source.model.FilterPresetList
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class ManageFilterPresetsTest {
    private class Check(name: String) : Filter.CheckBox(name)
    private class Tri(name: String) : Filter.TriState(name)
    private class Words(name: String) : Filter.Text(name)
    private class Pick(name: String, vararg options: String) : Filter.Select<String>(name, arrayOf(*options))
    private class Order(name: String = "Order") : Filter.Sort(name, arrayOf("Name", "Date"))
    private class Box(vararg inside: Filter<*>) : Filter.Group<Filter<*>>("More", inside.toList())

    private fun filters(vararg first: Filter<*>) = FilterList(
        *first,
        Check("Finished"),
        Order(),
        Box(Tri("Action"), Pick("Year", "Any", "2025", "2026"), Words("Author"), Order("Then by")),
    )

    private fun roundTrip(picked: FilterList, fresh: FilterList) =
        fresh.also { ManageFilterPresets.applyPresetState(it, ManageFilterPresets.serializeFilters(picked)) }

    @Test
    fun `a preset gives back what is inside a group too`() {
        val picked = filters()
        val group = (picked[2] as Box).state
        (group[0] as Tri).state = Filter.TriState.STATE_EXCLUDE
        (group[1] as Pick).state = 2
        (group[2] as Words).state = "null"
        (group[3] as Order).state = Filter.Sort.Selection(1, ascending = false)

        val fresh = (roundTrip(picked, filters())[2] as Box).state
        fresh.map { it.state } shouldBe
            listOf(Filter.TriState.STATE_EXCLUDE, 2, "null", Filter.Sort.Selection(1, ascending = false))
    }

    @Test
    fun `no sort chosen stays no sort`() {
        roundTrip(filters(), filters())[1].state shouldBe null
    }

    @Test
    fun `a filter the source added later doesn't shift the others`() {
        val picked = filters()
        (picked[0] as Check).state = true

        val fresh = roundTrip(picked, filters(Check("Dubbed")))
        fresh.take(2).map { it.state } shouldBe listOf(false, true)
    }

    @Test
    fun `renamed filters go by position while the list has the same length`() {
        val picked = FilterList(Check("Finished"))
        (picked[0] as Check).state = true
        roundTrip(picked, FilterList(Check("Abgeschlossen")))[0].state shouldBe true
        roundTrip(picked, FilterList(Check("Abgeschlossen"), Check("Neu"))).map { it.state } shouldBe
            listOf(false, false)
    }

    @Test
    fun `presets saved before keep working`() {
        val old = """[{"index":0,"name":"Finished","state":true},""" +
            """{"index":1,"name":"Order","state":{"index":1,"ascending":false}},""" +
            """{"index":2,"name":"More","state":[{"index":0,"name":"Action","state":1},""" +
            """{"index":1,"name":"Year","state":null}]}]"""
        val fresh = filters().also { ManageFilterPresets.applyPresetState(it, old) }
        fresh[0].state shouldBe true
        fresh[1].state shouldBe Filter.Sort.Selection(1, ascending = false)
        (fresh[2] as Box).state.take(2).map { it.state } shouldBe listOf(Filter.TriState.STATE_INCLUDE, 0)
    }

    @Test
    fun `an option the source no longer has keeps the default`() {
        val picked = FilterList(Pick("Year", "Any", "2025", "2026"))
        (picked[0] as Pick).state = 2
        roundTrip(picked, FilterList(Pick("Year", "Any")))[0].state shouldBe 0
    }

    @Test
    fun `presets stored without the favourite flag can be read`() {
        val stored = """{"presets":[{"id":1,"sourceId":2,"name":"A","filterState":"[]"}]}"""
        Json.decodeFromString<FilterPresetList>(stored).presets.single().isFavorite shouldBe false
    }

    @Test
    fun `only the chosen preset becomes a favourite, the default stays`() {
        val preferences = SourcePreferences(InMemoryPreferenceStore())
        val manager = ManageFilterPresets(preferences)
        preferences.filterPresets(2).set(
            FilterPresetList(listOf(FilterPreset(1, 2, "A", "[]", isDefault = true), FilterPreset(3, 2, "B", "[]"))),
        )

        manager.setFavorite(2, 3, favorite = true)
        manager.getPresets(2).presets.map { it.isDefault to it.isFavorite } shouldBe
            listOf(true to false, false to true)
        manager.setFavorite(2, 3, favorite = false)
        manager.getPresets(2).presets.none { it.isFavorite } shouldBe true
    }

    @Test
    fun `search text is kept apart from the presets, stays through a change and goes with its preset`() {
        val preferences = SourcePreferences(InMemoryPreferenceStore())
        val manager = ManageFilterPresets(preferences)
        manager.savePreset(2, "A", filters(), searchQuery = "sword")
        val id = manager.getPresets(2).presets.single().id
        manager.setFavorite(2, id, favorite = true)

        manager.getPreset(2, id)?.searchQuery shouldBe "sword"
        preferences.filterPresets(2).get().presets.single().searchQuery shouldBe null

        manager.deletePreset(2, id)
        preferences.filterPresetQueries(2).get() shouldBe emptyMap()
    }

    @Test
    fun `the default preset never carries search text`() {
        val preferences = SourcePreferences(InMemoryPreferenceStore())
        val manager = ManageFilterPresets(preferences)
        manager.savePreset(2, "A", filters(), setAsDefault = true, searchQuery = "sword")
        manager.getPresets(2).presets.single().searchQuery shouldBe null

        manager.savePreset(3, "B", filters(), searchQuery = "sword")
        manager.setDefaultPreset(3, manager.getPresets(3).presets.single().id)
        manager.getDefaultPresetState(3) shouldBe null
    }
}
