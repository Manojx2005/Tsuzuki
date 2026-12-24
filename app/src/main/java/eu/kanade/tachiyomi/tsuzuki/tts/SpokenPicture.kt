package eu.kanade.tachiyomi.tsuzuki.tts

import android.content.Context
import android.content.res.Configuration
import eu.kanade.tachiyomi.tsuzuki.reader.PICTURE_CHAR
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import java.util.Locale

/** Kokoro speaks English only, whatever language the app is in. */
private const val KOKORO_PICTURE = "Picture"

/**
 * What a voice says for [text]: [picture] in place of a picture. Only for the string handed to the voice; the text and
 * its chunks keep the character, as highlights and positions count on it.
 */
internal fun spokenText(text: String, picture: () -> String): String =
    if (PICTURE_CHAR in text) text.replace(PICTURE_CHAR.toString(), picture()) else text

/** Used for listening and for preparing audio: saved audio is found by the exact text. */
internal fun kokoroText(chunks: List<String>): List<String> = chunks.map { spokenText(it) { KOKORO_PICTURE } }

/** "Picture" in [locale], or in English when the app isn't translated into it. */
internal fun Context.pictureWord(locale: Locale): String {
    val configuration = Configuration(resources.configuration).apply { setLocale(locale) }
    return createConfigurationContext(configuration).stringResource(MR.strings.tsz_tts_picture)
}
