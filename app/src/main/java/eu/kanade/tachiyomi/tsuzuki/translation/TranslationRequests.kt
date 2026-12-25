package eu.kanade.tachiyomi.tsuzuki.translation

import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.interceptor.rateLimitExempt
import okhttp3.OkHttpClient
import tachiyomi.domain.translation.service.TranslationPreferences
import java.util.concurrent.TimeUnit

/**
 * The client for translation services, with the "Request timeout" from the settings. An AI model sends nothing until
 * its whole answer is ready, which can take longer than the app's usual limits for reading and for the whole call.
 */
internal fun translationClient(network: NetworkHelper, preferences: TranslationPreferences): OkHttpClient {
    val timeout = preferences.translationTimeoutMs().get()
    return network.client.newBuilder()
        .readTimeout(timeout, TimeUnit.MILLISECONDS)
        .writeTimeout(timeout, TimeUnit.MILLISECONDS)
        .callTimeout(timeout, TimeUnit.MILLISECONDS)
        .build()
        .rateLimitExempt()
}

/** DeepL knows a source language only without its region. */
internal fun deepLSource(language: String): String = language.uppercase().substringBefore('-').deepLName()

internal fun deepLTarget(language: String): String = language.uppercase().deepLName()

private fun String.deepLName() = when (this) {
    "ZH-CN" -> "ZH-HANS"
    "ZH-TW" -> "ZH-HANT"
    "NO" -> "NB"
    else -> this
}
