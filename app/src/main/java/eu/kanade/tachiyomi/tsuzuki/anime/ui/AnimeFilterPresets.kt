package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import eu.kanade.domain.source.interactor.ManageFilterPresets
import eu.kanade.domain.source.model.FilterPreset
import eu.kanade.domain.source.model.FilterPresetList
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.ui.browse.source.browse.FilterPresetsDialog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * The values of [filters] as a preset stores them: position, name and state, as [ManageFilterPresets] does for books.
 * Choices keep their label too, so a preset still means the same thing after the source reorders its list.
 */
internal fun encodeAnimeFilters(filters: List<AnimeFilter<*>>): String = encodeFilters(filters).toString()

private fun encodeFilters(filters: List<AnimeFilter<*>>): JsonArray = JsonArray(
    filters.mapIndexed { index, filter ->
        val state: JsonElement = when (filter) {
            is AnimeFilter.CheckBox -> JsonPrimitive(filter.state)
            is AnimeFilter.TriState -> JsonPrimitive(filter.state)
            is AnimeFilter.Text -> JsonPrimitive(filter.state)
            is AnimeFilter.Select<*> -> encodeChoice(filter.state, filter.values)
            is AnimeFilter.Sort -> filter.state?.let {
                JsonObject(encodeChoice(it.index, filter.values) + ("ascending" to JsonPrimitive(it.ascending)))
            } ?: JsonNull
            is AnimeFilter.Group<*> -> encodeFilters(filter.state.filterIsInstance<AnimeFilter<*>>())
            is AnimeFilter.Header, is AnimeFilter.Separator -> JsonNull
        }
        JsonObject(mapOf("index" to JsonPrimitive(index), "name" to JsonPrimitive(filter.name), "state" to state))
    },
)

private fun encodeChoice(index: Int, values: Array<*>): JsonObject = JsonObject(
    mapOf("index" to JsonPrimitive(index), "label" to JsonPrimitive(values.getOrNull(index)?.toString().orEmpty())),
)

/** Puts a stored preset onto [filters], the source's fresh list. What the source no longer has keeps its default. */
internal fun applyAnimeFilterPreset(filters: List<AnimeFilter<*>>, preset: String) {
    val stored = try {
        Json.parseToJsonElement(preset) as? JsonArray
    } catch (e: IllegalArgumentException) {
        AnimeLog.w("Could not read a filter preset", e)
        null
    }
    decodeFilters(filters, stored ?: return)
}

private fun decodeFilters(filters: List<AnimeFilter<*>>, stored: JsonArray) {
    stored.forEach { element ->
        val entry = element as? JsonObject ?: return@forEach
        val index = (entry["index"] as? JsonPrimitive)?.intOrNull ?: return@forEach
        val name = (entry["name"] as? JsonPrimitive)?.contentOrNull
        val filter = filters.getOrNull(index)?.takeIf { it.name == name }
            ?: filters.singleOrNull { it.name == name }
            ?: return@forEach
        val state = entry["state"]
        val value = state as? JsonPrimitive
        when (filter) {
            is AnimeFilter.CheckBox -> value?.booleanOrNull?.let { filter.state = it }
            is AnimeFilter.TriState -> value?.intOrNull?.takeIf { it in 0..2 }?.let { filter.state = it }
            is AnimeFilter.Text -> value?.contentOrNull?.let { filter.state = it }
            is AnimeFilter.Select<*> -> decodeChoice(state, filter.values)?.let { filter.state = it }
            is AnimeFilter.Sort -> if (state is JsonNull) {
                filter.state = null
            } else {
                decodeChoice(state, filter.values)?.let { choice ->
                    val ascending = ((state as JsonObject)["ascending"] as? JsonPrimitive)?.booleanOrNull ?: true
                    filter.state = AnimeFilter.Sort.Selection(choice, ascending)
                }
            }
            is AnimeFilter.Group<*> -> (state as? JsonArray)?.let {
                decodeFilters(filter.state.filterIsInstance<AnimeFilter<*>>(), it)
            }
            is AnimeFilter.Header, is AnimeFilter.Separator -> Unit
        }
    }
}

private fun decodeChoice(state: JsonElement?, values: Array<*>): Int? {
    val choice = state as? JsonObject ?: return null
    val label = (choice["label"] as? JsonPrimitive)?.contentOrNull ?: return null
    val index = (choice["index"] as? JsonPrimitive)?.intOrNull
    return index?.takeIf { values.getOrNull(it)?.toString() == label }
        ?: values.indices.singleOrNull { values[it].toString() == label }
}

/** Puts the source's default preset onto [filters] when presets apply by themselves. */
internal fun applyDefaultAnimePreset(presets: ManageFilterPresets, sourceId: Long, filters: List<AnimeFilter<*>>) {
    if (!presets.getAutoApplyEnabled()) return
    presets.getDefaultPresetState(sourceId)?.let { applyAnimeFilterPreset(filters, it) }
}

/** What a catalogue opens with: its default preset, or no filters. [freshFilters] is only asked for a preset. */
internal fun initialAnimeFilters(
    presets: ManageFilterPresets,
    sourceId: Long,
    freshFilters: () -> AnimeFilterList,
): AnimeFilterList {
    val preset = presets.getDefaultPresetState(sourceId)?.takeIf { presets.getAutoApplyEnabled() }
        ?: return AnimeFilterList()
    return freshFilters().also { applyAnimeFilterPreset(it, preset) }
}

/** The saved presets of an anime source, up to date from the first frame so its chips don't push the list down. */
@Composable
internal fun rememberAnimeFilterPresets(sourceId: Long): List<FilterPreset> {
    val manager = remember { Injekt.get<ManageFilterPresets>() }
    val saved = remember(sourceId) { manager.getPresets(sourceId).presets }
    return remember(sourceId) { manager.getPresetsFlow(sourceId) }.collectAsState(saved).value
}

/** The books' filter preset sheet for an anime source. [onLoad] gets the picked preset's stored values. */
@Composable
internal fun AnimeFilterPresetsSheet(
    sourceId: Long,
    presets: List<FilterPreset>,
    appliedFilters: AnimeFilterList,
    onDismiss: () -> Unit,
    onLoad: (String) -> Unit,
) {
    val preferences = remember { Injekt.get<SourcePreferences>() }
    val manager = remember { Injekt.get<ManageFilterPresets>() }
    val autoApply by preferences.autoApplyFilterPresets.collectAsState()
    FilterPresetsDialog(
        onDismissRequest = onDismiss,
        presets = presets,
        // The sheet only names the current filters; the book type has no anime equivalent to pass.
        currentFilters = FilterList(),
        autoApplyEnabled = autoApply,
        onSavePreset = { name, setAsDefault ->
            val stored = preferences.filterPresets(sourceId)
            val current = stored.get().presets
            val added = FilterPreset(
                id = System.currentTimeMillis(),
                sourceId = sourceId,
                name = name,
                filterState = encodeAnimeFilters(appliedFilters),
                isDefault = setAsDefault,
            )
            stored.set(
                FilterPresetList((if (setAsDefault) current.map { it.copy(isDefault = false) } else current) + added),
            )
        },
        onLoadPreset = { id -> presets.firstOrNull { it.id == id }?.let { onLoad(it.filterState) } },
        onDeletePreset = { manager.deletePreset(sourceId, it) },
        onSetDefaultPreset = { manager.setDefaultPreset(sourceId, it) },
        onSetFavoritePreset = { id, favorite -> manager.setFavorite(sourceId, id, favorite) },
        onToggleAutoApply = manager::setAutoApplyEnabled,
    )
}
