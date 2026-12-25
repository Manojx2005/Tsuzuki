package eu.kanade.tachiyomi.data.translation.engine

import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.tsuzuki.translation.deepLSource
import eu.kanade.tachiyomi.tsuzuki.translation.deepLTarget
import eu.kanade.tachiyomi.tsuzuki.translation.translationClient
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.translation.model.TranslationEngine
import tachiyomi.domain.translation.model.TranslationResult
import tachiyomi.domain.translation.model.TranslationResult.ErrorCode
import tachiyomi.domain.translation.service.TranslationPreferences

/** What the engines make of answers that are not a plain, complete translation. */
class TranslationAnswersTest {

    private val prefs = TranslationPreferences(InMemoryPreferenceStore())
    private val sent = mutableListOf<Request>()
    private var code = 200
    private var answer: (Request) -> String = { "" }

    private val network = mockk<NetworkHelper> {
        every { client } returns OkHttpClient.Builder()
            .addInterceptor { chain ->
                sent += chain.request()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("")
                    .body(answer(chain.request()).toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
    }

    @Test
    fun `free google reports a failure instead of returning the original text`() = runTest {
        code = 429

        google().error().errorCode shouldBe ErrorCode.RATE_LIMITED
    }

    @Test
    fun `free google reports an answer it can't read`() = runTest {
        answer = { "<html>Sorry</html>" }

        google().error()
    }

    @Test
    fun `free google looks for its token once, not for every text`() = runTest {
        answer = { if (it.method == "GET") "<html></html>" else """[[["salut","hi"]]]""" }

        google().texts("a", "b", "c") shouldBe listOf("salut", "salut", "salut")

        sent.count { it.method == "GET" } shouldBe 1
    }

    @Test
    fun `an answer that was cut off is not a translation`() = runTest {
        prefs.openAiApiKey().set("key")
        prefs.geminiApiKey().set("key")

        answer = { """{"choices":[{"message":{"role":"assistant","content":"sal"},"finish_reason":"length"}]}""" }
        OpenAITranslateEngine(network, prefs).error().errorCode shouldBe ErrorCode.TEXT_TOO_LONG

        answer = { """{"candidates":[{"content":{"parts":[{"text":"sal"}]},"finishReason":"MAX_TOKENS"}]}""" }
        GeminiTranslateEngine(network, prefs).error().errorCode shouldBe ErrorCode.TEXT_TOO_LONG
    }

    @Test
    fun `an answer without text is reported as empty`() = runTest {
        prefs.openAiApiKey().set("key")
        answer = { """{"choices":[{"message":{"role":"assistant","content":null},"finish_reason":"stop"}]}""" }

        OpenAITranslateEngine(network, prefs).error().message.shouldNotBeNull() shouldContain "Empty response"
    }

    @Test
    fun `gemini joins the parts and leaves its thoughts out`() = runTest {
        prefs.geminiApiKey().set("key")
        answer = {
            """{"candidates":[{"content":{"parts":[{"text":"hm","thought":true},{"text":"sa"},{"text":"lut"}]}}]}"""
        }

        GeminiTranslateEngine(network, prefs).texts("hi") shouldBe listOf("salut")
    }

    @Test
    fun `google cloud is told that it gets plain text`() = runTest {
        prefs.googleApiKey().set("key")
        answer = { """{"data":{"translations":[{"translatedText":"salut"}]}}""" }

        GoogleTranslateEngine(network, prefs).texts("hi") shouldBe listOf("salut")

        sent.single().text() shouldContain """"format":"text""""
    }

    @Test
    fun `an own service that takes one text gets one request for each`() = runTest {
        prefs.customHttpUrl().set("https://example.org/translate")
        prefs.customHttpRequestTemplate().set("""{"q": {text}}""")
        answer = { """{"translatedText":"${if ("one" in it.text()) "un" else "deux"}"}""" }

        CustomHttpTranslateEngine(network, prefs).texts("one", "two") shouldBe listOf("un", "deux")
    }

    @Test
    fun `an own service that answers several texts with one is an error`() = runTest {
        prefs.customHttpUrl().set("https://example.org/translate")
        answer = { """{"translatedText":"un"}""" }

        CustomHttpTranslateEngine(network, prefs).error("one", "two")
    }

    @Test
    fun `the timeout from the settings applies to the whole request`() {
        prefs.translationTimeoutMs().set(300_000)

        val client = translationClient(network, prefs)

        client.readTimeoutMillis shouldBe 300_000
        client.callTimeoutMillis shouldBe 300_000
    }

    @Test
    fun `deepl gets the names of languages that it knows`() {
        deepLSource("en-US") shouldBe "EN"
        deepLSource("zh-TW") shouldBe "ZH"
        deepLSource("no") shouldBe "NB"
        deepLTarget("en-US") shouldBe "EN-US"
        deepLTarget("zh-TW") shouldBe "ZH-HANT"
    }

    private fun google() = GoogleTranslateScraperEngine(network)

    private suspend fun TranslationEngine.texts(vararg texts: String) =
        translate(texts.toList(), "en", "fr").shouldBeInstanceOf<TranslationResult.Success>().translatedTexts

    private suspend fun TranslationEngine.error(vararg texts: String = arrayOf("hi")) =
        translate(texts.toList(), "en", "fr").shouldBeInstanceOf<TranslationResult.Error>()

    private fun Request.text() = Buffer().also { body!!.writeTo(it) }.readUtf8()
}
