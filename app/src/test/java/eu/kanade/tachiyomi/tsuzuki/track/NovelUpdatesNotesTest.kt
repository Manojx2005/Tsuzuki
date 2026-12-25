package eu.kanade.tachiyomi.tsuzuki.track

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NovelUpdatesNotesTest {

    @Test
    fun `notes with quotes, line breaks and other letters are read whole`() {
        val answer = """{"notes":"The \"best\" one<br\/>\u7b2c\u4e00\u7ae0","tags":"a, b"}0"""

        readNovelUpdatesNotes(answer) shouldBe NovelUpdatesNotes("The \"best\" one<br/>第一章", "a, b")
    }

    @Test
    fun `a novel without notes has empty ones`() {
        readNovelUpdatesNotes("""{"notes":"","tags":null}""") shouldBe NovelUpdatesNotes("", "")
    }

    @Test
    fun `an answer without notes to read is not taken for empty notes`() {
        readNovelUpdatesNotes("0") shouldBe null
        readNovelUpdatesNotes("<html><body>Log in</body></html>") shouldBe null
        readNovelUpdatesNotes("") shouldBe null
    }
}
