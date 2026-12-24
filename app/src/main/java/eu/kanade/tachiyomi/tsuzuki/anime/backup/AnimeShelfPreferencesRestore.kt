package eu.kanade.tachiyomi.tsuzuki.anime.backup

import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.IntPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeShelfRulePreferences
import tachiyomi.core.common.preference.PreferenceStore

/**
 * The shelf settings of a backup hold the shelf ids of the device that made it. This swaps them for this device's ids
 * ([shelfIds], backup id to local id) before the settings are restored: a rule on the wrong shelf could delete
 * episodes it was meant to keep. A setting of which no shelf is known here is left out, so the local one stays.
 */
internal fun List<BackupPreference>.withLocalAnimeShelves(
    shelfIds: Map<Long, Long>,
    store: PreferenceStore,
): List<BackupPreference> {
    val rules = AnimeShelfRulePreferences(store)
    val shelfSets = rules.shelfSets.mapTo(hashSetOf()) { it.key() }
    val defaultShelf = rules.defaultShelf.key()
    return mapNotNull { preference ->
        val value = preference.value
        when {
            preference.key in shelfSets && value is StringSetPreferenceValue -> {
                val local = value.value.mapNotNullTo(linkedSetOf()) { id -> shelfIds[id.toLongOrNull()]?.toString() }
                preference.copy(value = StringSetPreferenceValue(local))
                    .takeIf { value.value.isEmpty() || local.isNotEmpty() }
            }
            preference.key == defaultShelf && value is IntPreferenceValue ->
                if (value.value == AnimeShelfRulePreferences.ASK_FOR_SHELF) {
                    preference
                } else {
                    shelfIds[value.value.toLong()]?.let { preference.copy(value = IntPreferenceValue(it.toInt())) }
                }
            else -> preference
        }
    }
}
