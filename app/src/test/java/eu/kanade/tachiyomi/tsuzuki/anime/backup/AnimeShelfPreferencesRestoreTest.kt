package eu.kanade.tachiyomi.tsuzuki.anime.backup

import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.IntPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class AnimeShelfPreferencesRestoreTest {
    private val ids = mapOf(0L to 0L, 3L to 7L, 4L to 3L)

    @Test
    fun shelfRulesFollowTheShelfAndNotItsNumber() {
        assertEquals(setOf("0", "7", "3"), restored(DELETE_EXCLUDE, setOf("0", "3", "4")))
        assertEquals(setOf("7"), restored(DELETE_EXCLUDE, setOf("3", "99")))
    }

    @Test
    fun aRuleWithNoKnownShelfKeepsTheLocalOneAndAnEmptyRuleClearsIt() {
        assertEquals(null, restored(DELETE_EXCLUDE, setOf("99")))
        assertEquals(emptySet<String>(), restored(DELETE_EXCLUDE, emptySet()))
    }

    @Test
    fun theDefaultShelfMovesAndAskStaysAsk() {
        assertEquals(7, restoredDefault(3))
        assertEquals(-1, restoredDefault(-1))
        assertEquals(null, restoredDefault(99))
    }

    @Test
    fun otherSettingsAreUntouched() {
        val others = listOf(
            BackupPreference("library_update_categories", StringSetPreferenceValue(setOf("3"))),
            BackupPreference("default_category", IntPreferenceValue(3)),
        )
        assertEquals(others, others.withLocalAnimeShelves(ids, InMemoryPreferenceStore()))
    }

    private fun restored(key: String, value: Set<String>): Set<String>? =
        listOf(BackupPreference(key, StringSetPreferenceValue(value)))
            .withLocalAnimeShelves(ids, InMemoryPreferenceStore())
            .singleOrNull()?.let { (it.value as StringSetPreferenceValue).value }

    private fun restoredDefault(value: Int): Int? =
        listOf(BackupPreference("tsuzuki_anime_default_shelf", IntPreferenceValue(value)))
            .withLocalAnimeShelves(ids, InMemoryPreferenceStore())
            .singleOrNull()?.let { (it.value as IntPreferenceValue).value }

    private companion object {
        const val DELETE_EXCLUDE = "tsuzuki_anime_delete_exclude_shelves"
    }
}
