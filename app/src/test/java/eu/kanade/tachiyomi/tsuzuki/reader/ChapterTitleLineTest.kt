package eu.kanade.tachiyomi.tsuzuki.reader

import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.HtmlUtils
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChapterTitleLineTest {

    @Test
    fun `a title with more around the name is the title`() {
        listOf(
            "chapter 1: prologue" to "chapter 1",
            "chapter 1 the long road" to "chapter 1",
            "my book - chapter 1" to "chapter 1",
            "chapter 5 - rain" to "rain",
            "chapter 5 “rain”" to "rain",
            "rain: part two" to "rain",
            "第3章 雨" to "雨",
            "第3章　始まり" to "第3章",
        ).forEach { (text, name) -> assertEquals(true, isTitleWithExtras(text, name), text) }
    }

    @Test
    fun `a line of the story that uses the name is not`() {
        listOf(
            "rain fell on the old roof." to "rain",
            "the train was late." to "rain",
            "she hated the rain." to "rain",
            "12 soldiers came down the hill." to "12",
            "chapter 10" to "chapter 1",
            "雨が降っていた。" to "雨",
        ).forEach { (text, name) -> assertEquals(false, isTitleWithExtras(text, name), text) }
    }

    @Test
    fun `hiding the title keeps the first paragraph`() {
        val chapter = "<p>Rain fell on the old roof.</p><p>Nobody came.</p>"

        assertEquals(chapter, HtmlUtils.stripChapterTitle(chapter, "Rain"))
    }

    @Test
    fun `hiding the title keeps a chapter written in one block`() {
        val story = "The road was long. ".repeat(10)
        val chapter = "<div>Chapter 1<br>$story</div>"

        assertEquals(chapter, HtmlUtils.stripChapterTitle(chapter, "Chapter 1"))
    }
}
