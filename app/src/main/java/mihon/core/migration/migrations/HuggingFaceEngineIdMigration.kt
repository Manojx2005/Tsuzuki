package mihon.core.migration.migrations

import eu.kanade.tachiyomi.data.translation.engine.HuggingFaceTranslateEngine
import eu.kanade.tachiyomi.data.translation.engine.SystranTranslateEngine
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext
import tachiyomi.domain.translation.service.TranslationPreferences

/**
 * HuggingFace and SYSTRAN shared an engine id, and the app always ran HuggingFace for it. SYSTRAN keeps that id
 * now, so a reader with no SYSTRAN key moves to HuggingFace's own id and translation carries on as before.
 */
class HuggingFaceEngineIdMigration : Migration {
    override val version: Float = 33f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val preferences = migrationContext.get<TranslationPreferences>() ?: return false
        moveSharedEngineId(preferences)
        return true
    }
}

internal fun moveSharedEngineId(preferences: TranslationPreferences) {
    val selected = preferences.selectedEngineId()
    if (selected.get() == SystranTranslateEngine.ENGINE_ID && preferences.systranApiKey().get().isBlank()) {
        selected.set(HuggingFaceTranslateEngine.ENGINE_ID)
    }
}
