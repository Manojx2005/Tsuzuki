package eu.kanade.domain.source.interactor

import eu.kanade.domain.source.model.FilterPreset
import eu.kanade.domain.source.model.FilterPresetList
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.model.FilterList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import logcat.LogPriority
import logcat.logcat

class ManageFilterPresets(
    private val preferences: SourcePreferences,
) {
    fun getPresets(sourceId: Long): FilterPresetList {
        return withQueries(preferences.filterPresets(sourceId).get(), preferences.filterPresetQueries(sourceId).get())
    }

    fun getPresetsFlow(sourceId: Long): Flow<List<FilterPreset>> {
        return combine(
            preferences.filterPresets(sourceId).changes(),
            preferences.filterPresetQueries(sourceId).changes(),
            ::withQueries,
        )
            .map { it.presets }
    }

    private fun withQueries(list: FilterPresetList, queries: Map<Long, String>): FilterPresetList {
        if (queries.isEmpty()) return list
        return FilterPresetList(list.presets.map { it.copy(searchQuery = queries[it.id]) })
    }

    fun savePreset(
        sourceId: Long,
        name: String,
        filters: FilterList,
        setAsDefault: Boolean = false,
        searchQuery: String? = null,
    ): Result<Unit> = savePreset(sourceId, name, setAsDefault, searchQuery) { serializeFilters(filters) }

    /** [filterState] is asked for the stored form of the filters, which anime sources encode their own way. */
    fun savePreset(
        sourceId: Long,
        name: String,
        setAsDefault: Boolean,
        searchQuery: String?,
        filterState: () -> String,
    ): Result<Unit> {
        return runCatching {
            val currentPresets = preferences.filterPresets(sourceId).get()

            val newPreset = FilterPreset(
                id = System.currentTimeMillis(),
                sourceId = sourceId,
                name = name,
                filterState = filterState(),
                isDefault = setAsDefault,
            )

            val updatedPresets = if (setAsDefault) {
                currentPresets.presets.map { it.copy(isDefault = false) } + newPreset
            } else {
                currentPresets.presets + newPreset
            }

            // Query first: a query whose preset failed to save is never read, a preset without its
            // query would load as a plain filter preset.
            // Auto-apply only restores filters, so the default can't carry search text
            val query = searchQuery.takeIf { !setAsDefault }
            if (query != null) {
                val queries = preferences.filterPresetQueries(sourceId)
                queries.set(queries.get() + (newPreset.id to query))
            }
            preferences.filterPresets(sourceId).set(
                FilterPresetList(updatedPresets),
            )
            logcat(LogPriority.INFO) { "FilterPresets: Saved preset '$name' for sourceId=$sourceId" }
        }.onFailure { error ->
            logcat(LogPriority.ERROR) { "FilterPresets: Failed to save preset: ${error.message}" }
        }
    }

    fun getPreset(sourceId: Long, presetId: Long): FilterPreset? {
        return getPresets(sourceId).presets.find { it.id == presetId }
    }

    fun deletePreset(sourceId: Long, presetId: Long) {
        val currentPresets = preferences.filterPresets(sourceId).get()
        val presetToDelete = currentPresets.presets.find { it.id == presetId }
        val updatedPresets = currentPresets.presets.filter { it.id != presetId }
        preferences.filterPresets(sourceId).set(
            FilterPresetList(updatedPresets),
        )
        val queries = preferences.filterPresetQueries(sourceId)
        val storedQueries = queries.get()
        if (presetId in storedQueries) queries.set(storedQueries - presetId)
        logcat(LogPriority.INFO) { "FilterPresets: Deleted preset ${presetToDelete?.name ?: presetId}" }
    }

    fun setDefaultPreset(sourceId: Long, presetId: Long?) {
        // Auto-apply only restores filters, so a preset with search text can't be the default
        if (presetId != null && getPreset(sourceId, presetId)?.searchQuery != null) return
        val currentPresets = preferences.filterPresets(sourceId).get()
        val updatedPresets = currentPresets.presets.map { preset ->
            preset.copy(isDefault = preset.id == presetId)
        }
        preferences.filterPresets(sourceId).set(
            FilterPresetList(updatedPresets),
        )
        val defaultName = updatedPresets.find { it.isDefault }?.name
        logcat(LogPriority.INFO) { "FilterPresets: Set default preset to: $defaultName" }
    }

    /** Favourites show as chips in the source's catalogue. */
    fun setFavorite(sourceId: Long, presetId: Long, favorite: Boolean) {
        val currentPresets = preferences.filterPresets(sourceId).get()
        preferences.filterPresets(sourceId).set(
            FilterPresetList(
                currentPresets.presets.map { if (it.id == presetId) it.copy(isFavorite = favorite) else it },
            ),
        )
    }

    fun getDefaultPresetState(sourceId: Long): String? {
        return preferences.filterPresets(sourceId).get().presets.find { it.isDefault }?.filterState
    }

    fun getAutoApplyEnabled(): Boolean {
        return preferences.autoApplyFilterPresets.get()
    }

    fun setAutoApplyEnabled(enabled: Boolean) {
        preferences.autoApplyFilterPresets.set(enabled)
        logcat(LogPriority.INFO) { "FilterPresets: Auto-apply presets set to $enabled" }
    }

    companion object {
        fun serializeFilters(filters: FilterList): String {
            val filterStates = filters.mapIndexed { index, filter ->
                val stateJson = when (filter) {
                    is eu.kanade.tachiyomi.source.model.Filter.CheckBox -> JsonPrimitive(filter.state)
                    is eu.kanade.tachiyomi.source.model.Filter.TriState -> JsonPrimitive(filter.state)
                    is eu.kanade.tachiyomi.source.model.Filter.Text -> JsonPrimitive(filter.state)
                    is eu.kanade.tachiyomi.source.model.Filter.Select<*> -> JsonPrimitive(filter.state)
                    is eu.kanade.tachiyomi.source.model.Filter.Sort -> encodeSort(filter)
                    is eu.kanade.tachiyomi.source.model.Filter.Group<*> -> JsonArray(
                        filter.state.mapIndexed { i, groupFilter ->
                            // Break the long conditional into multiple lines to avoid exceeding max line length
                            val name = if (groupFilter is eu.kanade.tachiyomi.source.model.Filter<*>) {
                                groupFilter.name
                            } else {
                                ""
                            }
                            val groupState = when (groupFilter) {
                                is eu.kanade.tachiyomi.source.model.Filter.CheckBox -> JsonPrimitive(groupFilter.state)
                                is eu.kanade.tachiyomi.source.model.Filter.TriState -> JsonPrimitive(groupFilter.state)
                                is eu.kanade.tachiyomi.source.model.Filter.Text -> JsonPrimitive(groupFilter.state)
                                is eu.kanade.tachiyomi.source.model.Filter.Select<*> -> JsonPrimitive(groupFilter.state)
                                is eu.kanade.tachiyomi.source.model.Filter.Sort -> encodeSort(groupFilter)
                                else -> JsonNull
                            }
                            JsonObject(
                                mapOf(
                                    "index" to JsonPrimitive(i),
                                    "name" to JsonPrimitive(name),
                                    "state" to groupState,
                                ),
                            )
                        },
                    )
                    is eu.kanade.tachiyomi.source.model.Filter.Header -> JsonNull
                    is eu.kanade.tachiyomi.source.model.Filter.Separator -> JsonNull
                    else -> JsonNull
                }
                JsonObject(
                    mapOf(
                        "index" to JsonPrimitive(index),
                        "name" to JsonPrimitive(filter.name),
                        "state" to stateJson,
                    ),
                )
            }
            val result = JsonArray(filterStates).toString()
            return result
        }

        /** No sort chosen is an empty object, so a preset doesn't turn it into the first one. */
        private fun encodeSort(filter: eu.kanade.tachiyomi.source.model.Filter.Sort) = JsonObject(
            filter.state?.let {
                mapOf("index" to JsonPrimitive(it.index), "ascending" to JsonPrimitive(it.ascending))
            }.orEmpty(),
        )

        private fun decodeSort(filter: eu.kanade.tachiyomi.source.model.Filter.Sort, state: JsonObject) {
            if (state.isEmpty()) {
                filter.state = null
                return
            }
            val index = state["index"]?.jsonPrimitive?.intOrNull?.takeIf { it in filter.values.indices } ?: return
            val ascending = state["ascending"]?.jsonPrimitive?.booleanOrNull ?: true
            filter.state = eu.kanade.tachiyomi.source.model.Filter.Sort.Selection(index, ascending)
        }

        /**
         * The filter an entry was saved from. Sources add and move filters, so the name decides, as for anime. A
         * list of the same length whose names changed (another language) still goes by position.
         */
        private fun <T> List<T>.savedFrom(entry: JsonObject, savedSize: Int): T? {
            val index = entry["index"]?.jsonPrimitive?.intOrNull ?: return null
            val name = entry["name"]?.jsonPrimitive?.contentOrNull
            fun T.isNamed() = (this as? eu.kanade.tachiyomi.source.model.Filter<*>)?.name == name
            return getOrNull(index)?.takeIf { it.isNamed() }
                ?: singleOrNull { it.isNamed() }
                ?: getOrNull(index)?.takeIf { savedSize == size }
        }

        fun applyPresetState(filters: FilterList, presetState: String) {
            try {
                val states = Json.parseToJsonElement(presetState).jsonArray

                states.forEach { stateElement ->
                    val stateMap = stateElement.jsonObject
                    val filter = filters.savedFrom(stateMap, states.size) ?: return@forEach
                    val state = stateMap["state"]

                    when (filter) {
                        is eu.kanade.tachiyomi.source.model.Filter.CheckBox -> {
                            (state as? JsonPrimitive)?.booleanOrNull?.let { filter.state = it }
                        }
                        is eu.kanade.tachiyomi.source.model.Filter.TriState -> {
                            (state as? JsonPrimitive)?.intOrNull?.let { filter.state = it }
                        }
                        is eu.kanade.tachiyomi.source.model.Filter.Text -> {
                            (state as? JsonPrimitive)?.contentOrNull?.let { filter.state = it }
                        }
                        is eu.kanade.tachiyomi.source.model.Filter.Select<*> -> {
                            (state as? JsonPrimitive)?.intOrNull?.takeIf { it in filter.values.indices }
                                ?.let { filter.state = it }
                        }
                        is eu.kanade.tachiyomi.source.model.Filter.Sort -> {
                            (state as? JsonObject)?.let { decodeSort(filter, it) }
                        }
                        is eu.kanade.tachiyomi.source.model.Filter.Group<*> -> {
                            val groupStates = state as? JsonArray ?: return@forEach
                            groupStates.forEach { groupElement ->
                                val groupState = groupElement.jsonObject
                                val groupFilter = filter.state.savedFrom(groupState, groupStates.size)
                                val groupFilterState = groupState["state"]
                                val value = groupFilterState as? JsonPrimitive

                                when (groupFilter) {
                                    is eu.kanade.tachiyomi.source.model.Filter.CheckBox -> {
                                        value?.booleanOrNull?.let { groupFilter.state = it }
                                    }
                                    is eu.kanade.tachiyomi.source.model.Filter.TriState -> {
                                        value?.intOrNull?.let { groupFilter.state = it }
                                    }
                                    is eu.kanade.tachiyomi.source.model.Filter.Text -> {
                                        value?.contentOrNull?.let { groupFilter.state = it }
                                    }
                                    is eu.kanade.tachiyomi.source.model.Filter.Select<*> -> {
                                        value?.intOrNull
                                            ?.takeIf { it in groupFilter.values.indices }
                                            ?.let { groupFilter.state = it }
                                    }
                                    is eu.kanade.tachiyomi.source.model.Filter.Sort -> {
                                        (groupFilterState as? JsonObject)?.let { decodeSort(groupFilter, it) }
                                    }
                                    else -> Unit // Ignore other types
                                }
                            }
                        }
                        is eu.kanade.tachiyomi.source.model.Filter.Header -> Unit // No state to restore
                        is eu.kanade.tachiyomi.source.model.Filter.Separator -> Unit // No state to restore
                        else -> Unit
                    }
                }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR) { "FilterPresets: Failed to applyPresetState: ${e.message}" }
            }
        }
    }
}
