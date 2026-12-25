package eu.kanade.tachiyomi.data.track.novelupdates

import eu.kanade.tachiyomi.data.database.models.TrackImpl
import eu.kanade.tachiyomi.network.HttpException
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
import org.junit.jupiter.api.assertThrows

class NovelUpdatesTest {

    private val requests = mutableListOf<Request>()
    private var answer: (Request) -> String = { "" }
    private var code = 200
    private var customLists: String? = null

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
        every { it.trackPreferences.novelUpdatesUseCustomListMapping.get() } answers { customLists != null }
        every { it.trackPreferences.novelUpdatesCustomListMapping.get() } answers { customLists.orEmpty() }
    }

    @Test
    fun `a title with signs of its own is searched whole`() {
        runBlocking { tracker.search("Sword & Magic #1 + more") }

        requests.single().url.queryParameter("sh") shouldBe "Sword & Magic #1 + more"
    }

    @Test
    fun `a chapter that could not be sent is reported, so that it is sent later`() {
        code = 503

        assertThrows<HttpException> { runBlocking { tracker.update(readUpTo(12), didReadChapter = true) } }
    }

    @Test
    fun `nothing is saved over notes that could not be read`() {
        answer = { "0" }

        assertThrows<HttpException> { runBlocking { tracker.update(readUpTo(12), didReadChapter = true) } }

        // The list and the question for the notes, but no new notes.
        requests.size shouldBe 2
    }

    @Test
    fun `a novel on a list the person chose for finished ones stays finished`() {
        customLists = """{"${NovelUpdates.COMPLETED}":"9"}"""
        answer = { """<div class="sticon"><span class="sttitle"><a href="/reading-list/?list=9">Done</a></span></div>""" }

        val track = readUpTo(12).apply { status = NovelUpdates.COMPLETED }

        runBlocking { tracker.refresh(track) }.status shouldBe NovelUpdates.COMPLETED
    }

    @Test
    fun `without lists of their own the usual ones count`() {
        answer = { """<div class="sticon"><span class="sttitle"><a href="/reading-list/?list=3">Hold</a></span></div>""" }

        runBlocking { tracker.refresh(readUpTo(12)) }.status shouldBe NovelUpdates.ON_HOLD
    }

    private fun readUpTo(chapter: Int) = TrackImpl().apply {
        remote_id = 7
        status = NovelUpdates.READING
        last_chapter_read = chapter.toDouble()
    }
}
