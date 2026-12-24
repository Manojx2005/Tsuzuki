package eu.kanade.presentation.tsuzuki.browse

import eu.kanade.domain.source.model.FilterPreset
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FavouritePresetsTest {
    private fun preset(id: Long, state: String, favourite: Boolean) =
        FilterPreset(id, 1, "p$id", state, isFavorite = favourite)

    @Test
    fun `only favourites get a chip and the applied one is marked`() {
        val presets = listOf(preset(1, "a", true), preset(2, "b", false), preset(3, "c", true))
        favouritePresets(presets) { "c" }.map { it.preset.id to it.active } shouldBe listOf(1L to false, 3L to true)
    }

    @Test
    fun `nothing is marked while no filters apply`() {
        favouritePresets(listOf(preset(1, "a", true))) { null }.single().active shouldBe false
    }

    @Test
    fun `without favourites the filters are not encoded`() {
        favouritePresets(listOf(preset(1, "a", false))) { error("not needed") } shouldBe emptyList()
    }
}
