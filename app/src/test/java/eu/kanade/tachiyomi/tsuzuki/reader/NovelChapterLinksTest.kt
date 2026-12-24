package eu.kanade.tachiyomi.tsuzuki.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NovelChapterLinksTest {

    private fun site(vararg addresses: String) = addresses.mapIndexed { index, address ->
        LinkableChapter(index, address.substringAfter(".com")) { address }
    }

    private fun local(vararg urls: String) = urls.mapIndexed { index, url -> LinkableChapter(index, url) { null } }

    private fun <T> List<LinkableChapter<T>>.follow(href: String, from: Int = 0, here: Boolean = false) =
        NovelChapterLinks.find(href, this[from], this, HOST, here)

    private val site = site(
        "https://www.novels.com/book/1/",
        "https://www.novels.com/book/2/",
        "https://www.novels.com/book/3/?part=2",
    )

    private val epub = local(
        "Book/one.epub#OEBPS/Text/ch1.xhtml",
        "Book/one.epub#OEBPS/Text/ch 2.xhtml",
        "Book/one.epub#OEBPS/Notes/notes.xhtml#part1",
        "Book/one.epub#OEBPS/Notes/notes.xhtml#part2",
        "Book/two.epub#OEBPS/Text/ch3.xhtml",
        "Book/one.epub#OEBPS/Other/ch1.xhtml",
    )

    @Test
    fun `an address on the site matches whatever its scheme, www and last slash`() {
        site.follow("https://www.novels.com/book/2/") shouldBe LinkedChapter(1, null)
        site.follow("http://novels.com/book/2") shouldBe LinkedChapter(1, null)
        site.follow("//novels.com/book/2#end") shouldBe LinkedChapter(1, "end")
    }

    @Test
    fun `a relative address is read from the chapter's own`() {
        site.follow("../2/") shouldBe LinkedChapter(1, null)
        site.follow("/book/3?part=2") shouldBe LinkedChapter(2, null)
        site.follow("/book/3") shouldBe null
    }

    @Test
    fun `other addresses are not chapters`() {
        site.follow("https://other.com/book/2") shouldBe null
        site.follow("https://www.novels.com/") shouldBe null
        site.follow("https://www.novels.com:8080/book/2") shouldBe null
        site.follow("mailto:someone@novels.com") shouldBe null
        site.follow("javascript:next()") shouldBe null
        site.follow("#") shouldBe null
        site.follow("") shouldBe null
        epub.follow("https://www.novels.com/ch1.xhtml") shouldBe null
    }

    @Test
    fun `chapters on one page are told apart by the part after the hash, or not at all`() {
        val onePage = site("https://a.com/read#c1", "https://a.com/read#c2")
        onePage.follow("https://a.com/read#c2") shouldBe LinkedChapter(1, "c2")
        onePage.follow("https://a.com/read#c9") shouldBe null
        onePage.follow("https://a.com/read") shouldBe null
    }

    @Test
    fun `a link inside an EPUB leads to the file with that name in the same book`() {
        epub.follow("ch%202.xhtml") shouldBe LinkedChapter(1, null)
        epub.follow("../Text/ch%202.xhtml#p5") shouldBe LinkedChapter(1, "p5")
        epub.follow("https://$HOST/ch%202.xhtml#p5") shouldBe LinkedChapter(1, "p5")
        epub.follow("ch3.xhtml") shouldBe null
        epub.follow("missing.xhtml") shouldBe null
    }

    @Test
    fun `folders decide between files of the same name`() {
        epub.follow("../Other/ch1.xhtml") shouldBe LinkedChapter(5, null)
        epub.follow("https://$HOST/Other/ch1.xhtml") shouldBe LinkedChapter(5, null)
        epub.follow("ch1.xhtml", from = 1) shouldBe LinkedChapter(0, null)
    }

    @Test
    fun `entries that share a file are told apart by their own place`() {
        epub.follow("../Notes/notes.xhtml#part2") shouldBe LinkedChapter(3, "part2")
        epub.follow("../Notes/notes.xhtml") shouldBe LinkedChapter(2, null)
        epub.follow("notes.xhtml#n7", from = 3, here = true) shouldBe LinkedChapter(3, "n7")
        epub.follow("#n7", from = 3, here = false) shouldBe LinkedChapter(2, "n7")
        epub.follow("https://$HOST/#n7", from = 3, here = false) shouldBe LinkedChapter(2, "n7")
    }

    @Test
    fun `a place in the chapter itself stays in it`() {
        epub.follow("#note", here = true) shouldBe LinkedChapter(0, "note")
        site.follow("#note", here = true) shouldBe LinkedChapter(0, "note")
        site.follow("https://www.novels.com/book/1/#note", here = true) shouldBe LinkedChapter(0, "note")
    }

    @Test
    fun `a book that is a folder of pages`() {
        val folder = local("Book/01.html", "Book/02.html", "Other/03.html")
        folder.follow("02.html#x") shouldBe LinkedChapter(1, "x")
        folder.follow("https://$HOST/02.html") shouldBe LinkedChapter(1, null)
        folder.follow("03.html") shouldBe null
    }

    private companion object {
        const val HOST = "local.tsundoku.invalid"
    }
}
