package eu.kanade.tachiyomi.data.track.novellist

import eu.kanade.tachiyomi.data.database.models.TrackImpl
import eu.kanade.tachiyomi.network.HttpException
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.spyk
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class NovelListTest {

    private val methods = mutableListOf<String>()
    private var entryCode = 200
    private var entry = ""

    private val tracker = spyk(NovelList(1)).also {
        every { it.client } returns OkHttpClient.Builder()
            .addInterceptor { chain ->
                val method = chain.request().method
                methods += method
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(if (method == "GET") entryCode else 200)
                    .message("")
                    .body((if (method == "GET") entry else "").toResponseBody())
                    .build()
            }
            .build()
        every { it.getPassword() } returns "token"
    }

    private val track = TrackImpl().apply { tracking_url = "https://www.novellist.co/novels/a#uuid" }

    @Test
    fun `a novel that is already on the list keeps its chapters, status and rating`() {
        entry = """{"status":"COMPLETED","chapter_count":340,"rating":9}"""

        runBlocking { tracker.bind(track, hasReadChapters = false) }

        track.last_chapter_read shouldBe 340.0
        track.status shouldBe NovelList.COMPLETED
        track.score shouldBe 9.0
        methods shouldBe listOf("GET")
    }

    @Test
    fun `a novel that is not on the list is added`() {
        entryCode = 404

        runBlocking { tracker.bind(track, hasReadChapters = true) }

        track.status shouldBe NovelList.READING
        methods.last() shouldBe "PUT"
    }

    @Test
    fun `nothing is written when the list could not be read`() {
        entryCode = 503

        assertThrows<HttpException> { runBlocking { tracker.bind(track, hasReadChapters = true) } }

        methods shouldBe listOf("GET")
    }
}
