package eu.kanade.tachiyomi.data.translation.engine

import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.tsuzuki.translation.translationClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.domain.translation.model.LanguageCodes
import tachiyomi.domain.translation.model.TranslationEngine
import tachiyomi.domain.translation.model.TranslationResult
import tachiyomi.domain.translation.service.TranslationPreferences
import tachiyomi.domain.translation.service.TranslationPromptDefaults
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class GeminiTranslateEngine(
    private val networkHelper: NetworkHelper = Injekt.get(),
    private val preferences: TranslationPreferences = Injekt.get(),
) : TranslationEngine {

    private val client: OkHttpClient get() = translationClient(networkHelper, preferences)

    override val id: Long = ENGINE_ID
    override val name: String = "Gemini (Google AI)"
    override val requiresApiKey: Boolean = true
    override val isRateLimited: Boolean = true
    override val isOffline: Boolean = false

    override val supportedLanguages: List<Pair<String, String>> =
        LanguageCodes.COMMON_LANGUAGES

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Serializable
    private data class Part(val text: String = "", val thought: Boolean = false)

    @Serializable
    private data class Content(val parts: List<Part> = emptyList())

    @Serializable
    private data class GenerateRequest(
        val contents: List<Content>,
        val generationConfig: GenerationConfig? = null,
    )

    @Serializable
    private data class GenerationConfig(val thinkingConfig: ThinkingConfig)

    @Serializable
    private data class ThinkingConfig(val thinkingLevel: String)

    @Serializable
    private data class Candidate(val content: Content? = null, val finishReason: String? = null)

    @Serializable
    private data class GenerateResponse(val candidates: List<Candidate>? = null)

    override fun isConfigured(): Boolean {
        return preferences.geminiApiKey().get().isNotBlank() &&
            preferences.geminiModel().get().isNotBlank()
    }

    override val supportsModelList: Boolean = true

    override suspend fun listModels(): List<String> = withContext(Dispatchers.IO) {
        ModelLists.gemini(client, preferences.geminiApiKey().get())
    }

    override suspend fun translate(
        texts: List<String>,
        sourceLanguage: String,
        targetLanguage: String,
    ): TranslationResult = withContext(Dispatchers.IO) {
        val apiKey = preferences.geminiApiKey().get()
        val model = preferences.geminiModel().get().trim()

        if (apiKey.isBlank()) {
            return@withContext TranslationResult.Error(
                "Gemini API key not configured",
                TranslationResult.ErrorCode.API_KEY_MISSING,
            )
        }

        try {
            val translatedTexts = texts.map {
                translateSingleText(apiKey, model, it, sourceLanguage, targetLanguage)
            }
            TranslationResult.Success(translatedTexts)
        } catch (e: TranslationException) {
            TranslationResult.Error(
                e.message,
                e.errorCode,
            )
        } catch (e: Exception) {
            TranslationResult.Error(
                e.message ?: "Unknown error",
                TranslationResult.ErrorCode.UNKNOWN,
            )
        }
    }

    private suspend fun translateSingleText(
        apiKey: String,
        model: String,
        text: String,
        sourceLanguage: String,
        targetLanguage: String,
    ): String {
        val sourceLangName = LanguageCodes.getDisplayName(sourceLanguage)
        val targetLangName = LanguageCodes.getDisplayName(targetLanguage)
        val sourceLangDisplay = TranslationPromptDefaults.sourceLangDisplay(sourceLanguage, sourceLangName)

        val template = preferences.geminiPrompt().get()
            .ifBlank { TranslationPromptDefaults.DEFAULT_COMBINED_PROMPT }
        val prompt = TranslationPromptDefaults.apply(template, sourceLangDisplay, targetLangName, text)

        val thinkingLevel = preferences.geminiThinkingLevel().get()
        val request = GenerateRequest(
            contents = listOf(Content(parts = listOf(Part(prompt)))),
            generationConfig = thinkingLevel.ifBlank { null }?.let { GenerationConfig(ThinkingConfig(it)) },
        )

        val requestBody = json.encodeToString(GenerateRequest.serializer(), request)

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"

        val httpRequest = Request.Builder()
            .url(url)
            .post(requestBody.toRequestBody("application/json".toMediaType()))
            .header("Content-Type", "application/json")
            .header("x-goog-api-key", apiKey)
            .build()

        val response = client.newCall(httpRequest).await()
        val responseBody = response.use { it.body.string() }

        if (!response.isSuccessful) {
            val errorCode = when (response.code) {
                401, 403 -> TranslationResult.ErrorCode.API_KEY_INVALID
                429 -> TranslationResult.ErrorCode.RATE_LIMITED
                else -> TranslationResult.ErrorCode.UNKNOWN
            }
            // Try to extract the error payload from Gemini's response for better diagnostics
            val errorDetail = try {
                val el = json.parseToJsonElement(responseBody)
                val err = el.jsonObject["error"]?.jsonObject
                val msg = err?.get("message")?.jsonPrimitive?.content
                val status = err?.get("status")?.jsonPrimitive?.content
                listOfNotNull(status, msg).joinToString(" - ").ifEmpty { responseBody }
            } catch (_: Exception) {
                responseBody
            }

            throw TranslationException(
                "Gemini error: HTTP ${response.code}: $errorDetail",
                errorCode,
            )
        }

        val parsed = json.decodeFromString(GenerateResponse.serializer(), responseBody)

        val candidate = parsed.candidates?.firstOrNull()
        if (candidate?.finishReason == "MAX_TOKENS") {
            throw TranslationException("Gemini cut its answer off", TranslationResult.ErrorCode.TEXT_TOO_LONG)
        }
        // A long answer comes in several parts.
        val translation = candidate?.content?.parts?.filterNot { it.thought }?.joinToString("") { it.text }

        return translation?.trim()?.ifEmpty {
            throw TranslationException(
                "Empty response from Gemini",
                TranslationResult.ErrorCode.UNKNOWN,
            )
        } ?: throw TranslationException(
            "No candidate response",
            TranslationResult.ErrorCode.UNKNOWN,
        )
    }

    private class TranslationException(
        message: String,
        val errorCode: TranslationResult.ErrorCode,
    ) : Exception(message)

    companion object {
        const val ENGINE_ID = 8L
    }
}
