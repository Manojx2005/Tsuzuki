package mihon.core.migration

import mihon.core.migration.migrations.moveSharedEngineId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.translation.service.TranslationPreferences

class HuggingFaceEngineIdMigrationTest {

    private val preferences = TranslationPreferences(InMemoryPreferenceStore())

    private fun selectedAfterMove(id: Long): Long {
        preferences.selectedEngineId().set(id)
        moveSharedEngineId(preferences)
        return preferences.selectedEngineId().get()
    }

    @Test
    fun `the shared id without a SYSTRAN key was HuggingFace`() = assertEquals(12L, selectedAfterMove(5L))

    @Test
    fun `a reader with a SYSTRAN key keeps SYSTRAN`() {
        preferences.systranApiKey().set("key")
        assertEquals(5L, selectedAfterMove(5L))
    }

    @Test
    fun `other engines are left alone`() = assertEquals(6L, selectedAfterMove(6L))
}
