package eu.kanade.tachiyomi.data.track.novelupdates

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.spyk
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test

class NovelUpdatesTest {

    private val requests = mutableListOf<Request>()
    private var answer: (Request) -> String = { "" }
    private var code = 200

    private val tracker = spyk(NovelUpdates(1)).also {
        every { it.client } returns OkHttpClient.Builder()
            .addInterceptor { chain ->
                requests += chain.request()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("")
                    .body(answer(chain.request()).toResponseBody())
                    .build()
            }
            .build()
        every { it.getPassword() } returns "cookie=1"
    }

    @Test
    fun `a title with signs of its own is searched whole`() {
        runBlocking { tracker.search("Sword & Magic #1 + more") }

        requests.single().url.queryParameter("sh") shouldBe "Sword & Magic #1 + more"
    }
}
