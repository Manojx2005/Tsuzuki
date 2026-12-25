package eu.kanade.tachiyomi.data.track.ranobedb

import eu.kanade.tachiyomi.data.database.models.TrackImpl
import eu.kanade.tachiyomi.network.HttpException
import io.mockk.every
import io.mockk.spyk
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException

class RanobeDbTest {

    private var respond: () -> Int = { 200 }

    private val tracker = spyk(RanobeDb(1)).also {
        every { it.client } returns OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(respond())
                    .message("")
                    .body("".toResponseBody())
                    .build()
            }
            .build()
        every { it.getPassword() } returns "session"
    }

    private val track = TrackImpl().apply {
        remote_id = 7
        status = RanobeDb.READING
    }

    @Test
    fun `an update that was refused is reported, so that it is sent later`() {
        respond = { 401 }

        assertThrows<HttpException> { runBlocking { tracker.update(track, didReadChapter = true) } }
    }

    @Test
    fun `an update without a connection is reported`() {
        respond = { throw IOException("offline") }

        assertThrows<IOException> { runBlocking { tracker.update(track, didReadChapter = true) } }
    }

    @Test
    fun `an update that arrived is not reported`() {
        runBlocking { tracker.update(track, didReadChapter = true) }
    }
}
