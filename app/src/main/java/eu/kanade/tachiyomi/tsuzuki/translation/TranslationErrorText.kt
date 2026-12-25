package eu.kanade.tachiyomi.tsuzuki.translation

import android.content.Context
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.translation.model.TranslationResult
import tachiyomi.domain.translation.model.TranslationResult.ErrorCode
import tachiyomi.i18n.MR

/** What went wrong in the language of the app. The engines write their messages in English, for the log. */
internal fun ErrorCode.text(): StringResource? = when (this) {
    ErrorCode.API_KEY_MISSING -> MR.strings.tsz_translator_set_up
    ErrorCode.API_KEY_INVALID -> MR.strings.tsz_translator_key
    ErrorCode.RATE_LIMITED -> MR.strings.tsz_translator_busy
    ErrorCode.QUOTA_EXCEEDED -> MR.strings.tsz_translator_quota
    ErrorCode.SERVICE_UNAVAILABLE -> MR.strings.tsz_translator_down
    ErrorCode.LANGUAGE_NOT_SUPPORTED -> MR.strings.tsz_translator_language
    ErrorCode.TEXT_TOO_LONG -> MR.strings.tsz_translator_cut_off
    ErrorCode.UNKNOWN, ErrorCode.NETWORK_ERROR -> null
}

/** For an unknown error the words of the service itself say the most. */
internal fun TranslationResult.Error?.text(context: Context): String =
    this?.errorCode?.text()?.let { context.stringResource(it) }
        ?: this?.message?.takeUnless { it.isBlank() || it == "Unknown error" }
        ?: context.stringResource(MR.strings.tsz_translation_failed)
