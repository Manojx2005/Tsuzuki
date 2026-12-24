package eu.kanade.tachiyomi.tsuzuki.anime.player

import eu.kanade.tachiyomi.animesource.model.ThumbnailInfo
import eu.kanade.tachiyomi.animesource.model.TileInfo
import io.kotest.matchers.shouldBe
import okhttp3.Headers.Companion.headersOf
import org.junit.jupiter.api.Test

class AnimeSeekPreviewTest {

    private fun tile(ms: Long, sheet: Int = 0, x: Int = 0, y: Int = 0, width: Int = 160, height: Int = 90) =
        TileInfo(sheet, ms, x, y, width, height)

    private fun tiles(vararg tiles: TileInfo, urls: List<String> = listOf("a", "b")) =
        AnimeSeekTiles(ThumbnailInfo(tiles.toList(), urls))

    @Test
    fun `the picture is the last one that starts by then, in any order`() {
        val tiles = tiles(tile(20_000, sheet = 1), tile(5_000), tile(10_000, x = 160))
        tiles.at(0.0) shouldBe null
        tiles.at(4.999) shouldBe null
        tiles.at(5.0)?.timeMs shouldBe 5_000
        tiles.at(9.9)?.timeMs shouldBe 5_000
        tiles.at(10.0)?.x shouldBe 160
        tiles.at(20.0)?.let(tiles::url) shouldBe "b"
        tiles.at(86_400.0)?.timeMs shouldBe 20_000
        tiles.at(-1.0) shouldBe null
        tiles.at(Double.NaN) shouldBe null
        tiles.at(Double.POSITIVE_INFINITY) shouldBe null
    }

    @Test
    fun `tiles that can't be used are left out`() {
        val tiles = tiles(
            tile(0),
            tile(1_000, sheet = 3),
            tile(1_000, sheet = -1),
            tile(1_000, sheet = 1),
            tile(1_000, x = -1),
            tile(1_000, y = -160),
            tile(1_000, width = 0),
            tile(1_000, height = -90),
            tile(-1),
            urls = listOf("a", " "),
        )
        tiles.isEmpty shouldBe false
        tiles.dropped shouldBe 8
        tiles.at(100.0)?.timeMs shouldBe 0
        tiles(tile(0), urls = emptyList()).isEmpty shouldBe true
        tiles().isEmpty shouldBe true
        tiles().at(1.0) shouldBe null
    }

    @Test
    fun `a tile is cut out where it is in the sheet`() {
        animeSeekCrop(tile(0, x = 320, y = 90), 480, 180) shouldBe AnimeSeekCrop(320, 90, 160, 90)
        // The whole picture.
        animeSeekCrop(tile(0), 160, 90) shouldBe AnimeSeekCrop(0, 0, 160, 90)
        // A sheet decoded at half its size.
        animeSeekCrop(tile(0, x = 320, y = 90), 240, 90, sample = 2) shouldBe AnimeSeekCrop(160, 45, 80, 45)
    }

    @Test
    fun `a tile over the edge is cut to the sheet, one that is mostly outside is not used`() {
        animeSeekCrop(tile(0, x = 320, y = 90), 478, 179) shouldBe AnimeSeekCrop(320, 90, 158, 89)
        animeSeekCrop(tile(0, x = 320), 390, 90) shouldBe null
        animeSeekCrop(tile(0, x = 320), 320, 90) shouldBe null
        animeSeekCrop(tile(0, y = 900), 480, 180) shouldBe null
        animeSeekCrop(tile(0, x = Int.MAX_VALUE, width = Int.MAX_VALUE), 480, 180) shouldBe null
        animeSeekCrop(tile(0, x = 1, width = Int.MAX_VALUE), 480, 180) shouldBe null
        animeSeekCrop(tile(0), 0, 0) shouldBe null
    }

    @Test
    fun `large sheets are decoded smaller`() {
        animeSeekSample(1_600, 900) shouldBe 1
        animeSeekSample(3_200, 1_800) shouldBe 1
        animeSeekSample(6_400, 3_600) shouldBe 2
        animeSeekSample(20_000, 20_000) shouldBe 8
    }

    @Test
    fun `the preview follows the thumb and stays inside the screen`() {
        animeSeekCentre(0.25f, barLeft = 100f, barWidth = 400f, rtl = false) shouldBe 200f
        animeSeekCentre(0.25f, barLeft = 100f, barWidth = 400f, rtl = true) shouldBe 400f
        animeSeekCentre(Float.NaN, barLeft = 100f, barWidth = 400f, rtl = false) shouldBe 100f
        animeSeekCentre(1.5f, barLeft = 100f, barWidth = 400f, rtl = false) shouldBe 500f

        animeSeekLeft(300f, width = 160, from = 8, to = 592) shouldBe 220
        animeSeekLeft(40f, width = 160, from = 8, to = 592) shouldBe 8
        animeSeekLeft(590f, width = 160, from = 8, to = 592) shouldBe 432
        // A window narrower than the picture: centred, never an exception.
        animeSeekLeft(40f, width = 160, from = 8, to = 108) shouldBe -22
    }

    @Test
    fun `pictures get the video's headers without the ones for its stream`() {
        val headers = animeSeekPictureHeaders(
            headersOf("Referer", "https://a.example/", "range", "bytes=0-", "Host", "v.example", "Cookie", "a=b"),
        )
        headers.names() shouldBe setOf("Referer", "Cookie")
    }

    @Test
    fun `a source's own picture loader is found below the library class`() {
        open class Library {
            open fun getImageTile() = Unit
        }
        open class Plain : Library()
        open class Own : Library() {
            override fun getImageTile() = Unit
        }
        class Child : Own()
        classOverridesMethod(Plain::class.java, Library::class.java, "getImageTile") shouldBe false
        classOverridesMethod(Own::class.java, Library::class.java, "getImageTile") shouldBe true
        classOverridesMethod(Child::class.java, Library::class.java, "getImageTile") shouldBe true
    }
}
