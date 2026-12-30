package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.source.interactor.ManageFilterPresets
import eu.kanade.domain.source.model.FilterPreset
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.tsuzuki.anime.ui.encodeAnimeFilters
import tachiyomi.presentation.core.components.material.padding

/** A preset with a chip: [active] while the catalogue shows exactly its filters. */
internal data class FavouritePreset(val preset: FilterPreset, val active: Boolean)

/**
 * The favourites among [presets]. [appliedState] is only asked for when there is one, as it encodes every filter.
 * A preset saved with search text is only active while the catalogue searches for that text, [query].
 */
internal fun favouritePresets(
    presets: List<FilterPreset>,
    query: String? = null,
    appliedState: () -> String?,
): List<FavouritePreset> {
    val favourites = presets.filter { it.isFavorite }.ifEmpty { return emptyList() }
    val applied = appliedState()
    return favourites.map {
        val sameSearch = it.searchQuery == null || it.searchQuery == query
        FavouritePreset(it, it.filterState == applied && sameSearch)
    }
}

/** Books: the favourites' chips, for the catalogue's own chip row. [applied] is null while no filters apply. */
@Composable
internal fun FavouriteBookPresetChips(
    presets: List<FilterPreset>,
    applied: FilterList?,
    query: String?,
    onApply: (Long) -> Unit,
) {
    favouritePresets(presets, query) { applied?.let(ManageFilterPresets::serializeFilters) }
        .forEach { PresetChip(it, onClick = { onApply(it.preset.id) }) }
}

/** Anime has no chip row of its own, so this is one, and nothing at all without favourites. */
@Composable
internal fun FavouriteAnimePresetChips(
    presets: List<FilterPreset>,
    applied: AnimeFilterList?,
    query: String?,
    onApply: (FilterPreset) -> Unit,
) {
    val favourites = favouritePresets(presets, query) { applied?.let(::encodeAnimeFilters) }.ifEmpty { return }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        favourites.forEach { PresetChip(it, onClick = { onApply(it.preset) }) }
    }
}

@Composable
private fun PresetChip(favourite: FavouritePreset, onClick: () -> Unit) {
    FilterChip(
        selected = favourite.active,
        onClick = onClick,
        leadingIcon = {
            Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize))
        },
        label = {
            Text(
                favourite.preset.name,
                Modifier.widthIn(max = 200.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}
