package eu.kanade.tachiyomi.tsuzuki.anime.player

import eu.kanade.tachiyomi.animesource.model.ThumbnailInfo
import eu.kanade.tachiyomi.animesource.model.TileInfo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException

/** Sheets are strings here, and a picture is "sheet@x". Two pictures of 10 s to a sheet. */
@OptIn(ExperimentalCoroutinesApi::class)
class AnimeSeekPicturesTest {
    private val requests = mutableListOf<String>()
    private val cancelled = mutableListOf<String>()
    private val info = ThumbnailInfo(
        List(8) { TileInfo(it / 2, it * 10_000L, it % 2 * 160, 0, 160, 90) },
        listOf("s0", "s1", "s2", "s3"),
    )

    private fun TestScope.pictures(
        find: suspend () -> AnimeSeekTiles? = { AnimeSeekTiles(info) },
        maxBytes: Int = 100,
        load: suspend (String) -> String? = { url ->
            try {
                delay(1_000)
                url
            } catch (e: CancellationException) {
                cancelled += url
                throw e
            }
        },
    ) = AnimeSeekPictures<String, String>(
        find = find,
        load = {
            requests += it
            load(it)
        },
        // The last picture lies outside its sheet.
        crop = { sheet, tile -> "$sheet@${tile.x}".takeIf { tile.timeMs < 70_000 } },
        sizeOf = { 10 },
        maxBytes = maxBytes,
    ).also { backgroundScope.launch { it.run() } }

    private fun ready(picture: String) = AnimeSeekPicture.Ready(picture)

    @Test
    fun `nothing is loaded before the finger drags`() = runTest {
        val pictures = pictures()
        advanceTimeBy(60_000)
        requests shouldBe emptyList()
        pictures.picture.value shouldBe AnimeSeekPicture.None
    }

    @Test
    fun `moving within a sheet keeps its one request, and later pictures come from the cache`() = runTest {
        val pictures = pictures()
        pictures.show(1.0)
        advanceTimeBy(500)
        pictures.picture.value shouldBe AnimeSeekPicture.Loading
        pictures.show(12.0)
        advanceTimeBy(700)
        pictures.picture.value shouldBe ready("s0@160")
        pictures.show(3.0)
        runCurrent()
        pictures.picture.value shouldBe ready("s0@0")
        pictures.show(null)
        runCurrent()
        pictures.picture.value shouldBe AnimeSeekPicture.None
        pictures.show(4.0)
        runCurrent()
        pictures.picture.value shouldBe ready("s0@0")
        requests shouldBe listOf("s0")
        cancelled shouldBe emptyList()
    }

    @Test
    fun `leaving a sheet cancels its request, and a quick pass asks for nothing`() = runTest {
        val pictures = pictures()
        pictures.show(1.0)
        advanceTimeBy(500)
        for (seconds in listOf(21.0, 41.0, 61.0)) {
            pictures.show(seconds)
            advanceTimeBy(30)
        }
        advanceTimeBy(1_200)
        pictures.picture.value shouldBe ready("s3@0")
        requests shouldBe listOf("s0", "s3")
        cancelled shouldBe listOf("s0")
    }

    @Test
    fun `letting go cancels the request`() = runTest {
        val pictures = pictures()
        pictures.show(1.0)
        advanceTimeBy(500)
        pictures.show(null)
        advanceTimeBy(5_000)
        cancelled shouldBe listOf("s0")
        pictures.picture.value shouldBe AnimeSeekPicture.None
    }

    @Test
    fun `a failed sheet leaves the time only and is asked for at most twice`() = runTest {
        val pictures = pictures(load = { url -> if (url == "s0") throw IOException("HTTP 404") else url })
        repeat(4) {
            pictures.show(1.0)
            advanceTimeBy(200)
            pictures.picture.value shouldBe AnimeSeekPicture.None
            pictures.show(21.0)
            advanceTimeBy(200)
            pictures.picture.value shouldBe ready("s1@0")
        }
        requests shouldBe listOf("s0", "s1", "s0")
    }

    @Test
    fun `a picture outside its sheet leaves the time only, its neighbour still shows`() = runTest {
        val pictures = pictures()
        pictures.show(75.0)
        advanceTimeBy(1_200)
        pictures.picture.value shouldBe AnimeSeekPicture.None
        pictures.show(65.0)
        runCurrent()
        pictures.picture.value shouldBe ready("s3@0")
        requests shouldBe listOf("s3")
    }

    @Test
    fun `a sheet the source doesn't give leaves the time only`() = runTest {
        val pictures = pictures(load = { null })
        pictures.show(1.0)
        advanceTimeBy(200)
        pictures.picture.value shouldBe AnimeSeekPicture.None
    }

    @Test
    fun `a time limit inside the extension is a failure, not the end of the preview`() = runTest {
        val pictures = pictures(load = { url -> if (url == "s0") throw CancellationException("own limit") else url })
        pictures.show(1.0)
        advanceTimeBy(200)
        pictures.picture.value shouldBe AnimeSeekPicture.None
        pictures.show(21.0)
        advanceTimeBy(200)
        pictures.picture.value shouldBe ready("s1@0")
    }

    @Test
    fun `the cache drops the sheet used longest ago and always keeps the newest`() = runTest {
        val pictures = pictures(maxBytes = 20, load = { it })
        for (seconds in listOf(1.0, 21.0, 1.0, 41.0, 1.0, 21.0)) {
            pictures.show(seconds)
            advanceTimeBy(200)
        }
        // s1 was the oldest when s2 came, so only s1 is loaded again.
        requests shouldBe listOf("s0", "s1", "s2", "s1")

        requests.clear()
        val tiny = pictures(maxBytes = 1, load = { it })
        tiny.show(1.0)
        advanceTimeBy(200)
        tiny.show(null)
        runCurrent()
        tiny.show(1.0)
        runCurrent()
        tiny.picture.value shouldBe ready("s0@0")
        requests shouldBe listOf("s0")
    }

    @Test
    fun `a source without pictures, or whose list fails, shows the time only`() = runTest {
        val sources = listOf<suspend () -> AnimeSeekTiles?>(
            { null },
            { AnimeSeekTiles(ThumbnailInfo(emptyList(), emptyList())) },
            { throw IllegalStateException("Incompatible anime source") },
        )
        for (find in sources) {
            val pictures = pictures(find = find)
            pictures.show(1.0)
            advanceTimeBy(5_000)
            pictures.picture.value shouldBe AnimeSeekPicture.None
        }
        requests shouldBe emptyList()
    }

    @Test
    fun `a list that arrives during the drag is used at once`() = runTest {
        val pictures = pictures(
            find = {
                delay(2_000)
                AnimeSeekTiles(info)
            },
        )
        pictures.show(25.0)
        advanceTimeBy(1_900)
        pictures.picture.value shouldBe AnimeSeekPicture.None
        advanceTimeBy(1_300)
        pictures.picture.value shouldBe ready("s1@0")
    }
}
