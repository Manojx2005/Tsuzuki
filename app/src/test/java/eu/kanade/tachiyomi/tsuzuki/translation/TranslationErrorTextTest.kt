package eu.kanade.tachiyomi.tsuzuki.translation

import android.content.Context
import dev.icerock.moko.resources.StringResource
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.translation.model.TranslationResult
import tachiyomi.domain.translation.model.TranslationResult.ErrorCode
import tachiyomi.i18n.MR

class TranslationErrorTextTest {

    private val context = mockk<Context>()

    @BeforeEach
    fun setUp() {
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { context.stringResource(any<StringResource>()) } answers {
            when (secondArg<StringResource>()) {
                MR.strings.tsz_translation_failed -> "failed"
                MR.strings.tsz_translator_key -> "key"
                else -> "other"
            }
        }
    }

    @AfterEach
    fun tearDown() = unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")

    @Test
    fun `a known error is told in the language of the app`() {
        val error = TranslationResult.Error("Invalid API key", ErrorCode.API_KEY_INVALID)

        assertEquals("key", error.text(context))
    }

    @Test
    fun `an unknown error shows the words of the service`() {
        assertEquals("Model Not Exist", TranslationResult.Error("Model Not Exist").text(context))
    }

    @Test
    fun `without any words it only says that it failed`() {
        val none: TranslationResult.Error? = null

        assertEquals("failed", TranslationResult.Error("").text(context))
        assertEquals("failed", TranslationResult.Error("Unknown error").text(context))
        assertEquals("failed", none.text(context))
    }
}
