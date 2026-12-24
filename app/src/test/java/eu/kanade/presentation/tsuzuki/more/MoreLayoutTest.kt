package eu.kanade.presentation.tsuzuki.more

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MoreLayoutTest {

    private val phone = moreLayout(contentWidth = 336, screenHeight = 780, fontScale = 1f)

    @Test
    fun `a phone has two columns with settings directly under the switches`() {
        phone shouldBe MoreLayout(columns = 2, flat = false)
        moreRows(phone, showAnime = false) shouldContainExactly listOf(
            listOf(MoreTile.DOWNLOADED_ONLY, MoreTile.INCOGNITO),
            listOf(MoreTile.SETTINGS, MoreTile.HISTORY),
            listOf(MoreTile.DOWNLOAD_QUEUE, MoreTile.STATISTICS),
            listOf(MoreTile.CATEGORIES, MoreTile.DATA_AND_STORAGE),
            listOf(MoreTile.HELP, MoreTile.ABOUT),
        )
    }

    @Test
    fun `an upright tablet keeps two columns and a sideways one has four`() {
        moreLayout(contentWidth = 620, screenHeight = 1205, fontScale = 1f).columns shouldBe 2
        moreLayout(contentWidth = 1080, screenHeight = 753, fontScale = 1f) shouldBe MoreLayout(4, flat = false)
    }

    @Test
    fun `a phone on its side has four low tiles across`() {
        moreLayout(contentWidth = 716, screenHeight = 360, fontScale = 1f) shouldBe MoreLayout(4, flat = true)
    }

    @Test
    fun `very large text has one column on a phone`() {
        moreLayout(contentWidth = 336, screenHeight = 780, fontScale = 1.5f).columns shouldBe 1
        moreLayout(contentWidth = 620, screenHeight = 1205, fontScale = 2f).columns shouldBe 2
    }

    @Test
    fun `with four columns the two switches fill the first row`() {
        moreRows(MoreLayout(4, flat = false), showAnime = false).first() shouldContainExactly
            listOf(MoreTile.DOWNLOADED_ONLY, MoreTile.INCOGNITO)
    }

    @Test
    fun `every destination is on every layout and anime only while it is off`() {
        listOf(1, 2, 4).forEach { columns ->
            val layout = MoreLayout(columns, flat = false)
            moreRows(layout, showAnime = false).flatten() shouldContainExactly MoreTile.entries - MoreTile.ANIME
            moreRows(layout, showAnime = true).last() shouldContainExactly listOf(MoreTile.ANIME)
            moreRows(layout, showAnime = true).forEach { row -> (row.sumOf(layout::span) <= columns) shouldBe true }
        }
    }

    @Test
    fun `the queue shows a number only when something is waiting`() {
        moreQueueNumber(0) shouldBe null
        moreQueueNumber(3) shouldBe "3"
    }
}
