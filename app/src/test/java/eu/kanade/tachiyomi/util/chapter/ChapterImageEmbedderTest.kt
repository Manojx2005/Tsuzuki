package eu.kanade.tachiyomi.util.chapter

import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.network.NetworkHelper
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.download.service.NovelDownloadPreferences
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger

class ChapterImageEmbedderTest {

    private val embedder = ChapterImageEmbedder(
        networkHelper = mockk<NetworkHelper>(relaxed = true),
        novelDownloadPreferences = mockk<NovelDownloadPreferences>(relaxed = true),
    )

    @Test
    fun `absolute urls are returned unchanged`() {
        assertEquals("https://cdn.com/a.jpg", embedder.resolveUrl("https://cdn.com/a.jpg", "https://x.com/ch1"))
        assertEquals("http://cdn.com/a.jpg", embedder.resolveUrl("http://cdn.com/a.jpg", null))
    }

    @Test
    fun `protocol-relative urls inherit https`() {
        assertEquals("https://cdn.com/a.jpg", embedder.resolveUrl("//cdn.com/a.jpg", "https://x.com/ch1"))
    }

    @Test
    fun `root-relative urls resolve against the base host`() {
        assertEquals(
            "https://x.com/images/a.jpg",
            embedder.resolveUrl("/images/a.jpg", "https://x.com/novel/ch1"),
        )
    }

    @Test
    fun `relative urls resolve against the base path`() {
        assertEquals(
            "https://x.com/novel/images/a.jpg",
            embedder.resolveUrl("images/a.jpg", "https://x.com/novel/ch1"),
        )
    }

    @Test
    fun `relative url with no base url is returned as-is`() {
        assertEquals("images/a.jpg", embedder.resolveUrl("images/a.jpg", null))
    }

    @Test
    fun `root-relative url with no base url is returned as-is`() {
        assertEquals("/images/a.jpg", embedder.resolveUrl("/images/a.jpg", null))
    }

    @Test
    fun `malformed base url falls back to the original relative url`() {
        assertEquals("images/a.jpg", embedder.resolveUrl("images/a.jpg", "not a url"))
    }

    @Test
    fun `only images from the site itself keep its pacing`() {
        assertTrue(embedder.isSameSite("https://x.com/a.jpg", "https://x.com/ch1"))
        assertTrue(embedder.isSameSite("https://img.x.com/a.jpg", "https://www.x.com/ch1"))
        assertFalse(embedder.isSameSite("https://cdn.com/a.jpg", "https://x.com/ch1"))
        assertFalse(embedder.isSameSite("https://alice.github.io/a.jpg", "https://bob.github.io/ch1"))
        // An unknown site stays paced.
        assertTrue(embedder.isSameSite("https://cdn.com/a.jpg", null))
    }

    @Test
    fun `chapter images load side by side and each lands on its own tag`() = runBlocking {
        val active = AtomicInteger()
        val most = AtomicInteger()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            most.accumulateAndGet(active.incrementAndGet(), ::maxOf)
            Thread.sleep(50)
            active.decrementAndGet()
            val name = chain.request().url.pathSegments.last()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).message("Fixture")
                .code(if (name == "3.svg") 404 else 200)
                .body(name.toResponseBody("image/svg+xml".toMediaType()))
                .build()
        }.build()
        val files = mutableMapOf<String, ByteArrayOutputStream>()
        val folder = mockk<UniFile> {
            every { findFile(any()) } answers { null }
            every { createFile(any()) } answers {
                val stream = ByteArrayOutputStream().also { files[firstArg()] = it }
                mockk { every { openOutputStream() } returns stream }
            }
        }
        val embedder = ChapterImageEmbedder(
            networkHelper = mockk { every { this@mockk.client } returns client },
            novelDownloadPreferences = mockk(relaxed = true) {
                every { downloadChapterImages().get() } returns true
                every { maxImageSizeKb().get() } returns 0
                every { imageCompressionQuality().get() } returns 80
            },
        )
        val html = (0 until 12).joinToString("") { "<img src=\"https://cdn.com/$it.svg\">" }

        val result = embedder.processHtml(html, "https://x.com/ch1", folder)

        assertEquals(4, most.get())
        assertEquals(11, files.size)
        val sources = Regex("src=\"([^\"]+)\"").findAll(result).map { it.groupValues[1] }.toList()
        assertEquals("https://cdn.com/3.svg", sources[3])
        sources.forEachIndexed { index, source ->
            if (index != 3) assertEquals("$index.svg", files.getValue(source.substringAfterLast('/')).toString())
        }
    }
}
