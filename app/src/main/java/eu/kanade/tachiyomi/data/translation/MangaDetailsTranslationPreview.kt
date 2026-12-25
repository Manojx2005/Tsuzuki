package eu.kanade.tachiyomi.data.translation

import eu.kanade.presentation.manga.components.translationFailureMessage
import kotlinx.coroutines.CancellationException
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.translation.model.TranslationResult
import tachiyomi.domain.translation.service.TranslationPreferences

data class MangaDetailsTranslationPreview(
    val title: String? = null,
    val description: String? = null,
    val genres: List<String>? = null,
    val error: String? = null,
)

internal suspend fun loadMangaDetailsTranslation(
    manga: Manga,
    translationEngineManager: TranslationEngineManager,
    translationPreferences: TranslationPreferences,
    failed: String,
    errorText: (TranslationResult.Error) -> String? = { it.message },
): MangaDetailsTranslationPreview {
    var translatedTitle: String? = null
    var translatedDescription: String? = null
    var translatedGenres: List<String>? = null
    var error: String? = null

    try {
        val engine = translationEngineManager.getSelectedEngine()

        val sourceLang = translationPreferences.sourceLanguage().get()
        val targetLang = translationPreferences.targetLanguage().get()

        // Translate title
        val titleResult = engine.translateSingle(
            manga.title,
            sourceLanguage = sourceLang,
            targetLanguage = targetLang,
        )
        when (titleResult) {
            is TranslationResult.Success -> {
                translatedTitle = titleResult.translatedTexts.firstOrNull()
            }
            is TranslationResult.Error -> {
                error = translationFailureMessage(failed, errorText(titleResult).takeUnless { it == failed })
                translationEngineManager.logcat { "Title translation error: ${titleResult.message}" }
            }
        }

        // Translate description if present
        manga.description?.let { desc ->
            if (desc.isNotBlank()) {
                val descResult = engine.translateSingle(
                    desc,
                    sourceLanguage = sourceLang,
                    targetLanguage = targetLang,
                )
                when (descResult) {
                    is TranslationResult.Success -> {
                        translatedDescription = descResult.translatedTexts.firstOrNull()
                    }
                    is TranslationResult.Error -> {
                        // Don't fail the whole dialog if description fails
                        translatedDescription = null
                    }
                }
            }
        }

        // Translate genres if present
        val genres = manga.genre
        if (!genres.isNullOrEmpty()) {
            val genresResult = engine.translate(genres, sourceLanguage = sourceLang, targetLanguage = targetLang)
            when (genresResult) {
                is TranslationResult.Success -> {
                    translatedGenres = genresResult.translatedTexts
                }
                is TranslationResult.Error -> {
                    // Don't fail if genre translation fails
                    translatedGenres = null
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        error = translationFailureMessage(failed, e.message)
    }

    return MangaDetailsTranslationPreview(translatedTitle, translatedDescription, translatedGenres, error)
}
