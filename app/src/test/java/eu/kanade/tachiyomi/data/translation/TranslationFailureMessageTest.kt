package eu.kanade.tachiyomi.data.translation

import eu.kanade.presentation.manga.components.translationFailureMessage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TranslationFailureMessageTest {
    @Test
    fun `absent engine detail shows only the localized fallback`() {
        assertEquals("翻訳できませんでした", translationFailureMessage("翻訳できませんでした", null))
        assertEquals("Übersetzung fehlgeschlagen", translationFailureMessage("Übersetzung fehlgeschlagen", "  "))
    }

    @Test
    fun `an engine detail is retained after the localized heading`() {
        assertEquals("Échec de la traduction: quota", translationFailureMessage("Échec de la traduction", "quota"))
    }
}
