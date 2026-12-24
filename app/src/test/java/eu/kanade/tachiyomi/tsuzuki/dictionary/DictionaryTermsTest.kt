package eu.kanade.tachiyomi.tsuzuki.dictionary

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DictionaryTermsTest {
    @Test
    fun selectsWordsAtPunctuationAndNormalizesWidthAndCase() {
        assertEquals(DictionaryTerm("steadied", DictionaryLanguage.English), dictionaryTerm("…“ＳＴＥＡＤＩＥＤ!”"))
        assertEquals(DictionaryTerm("食べました", DictionaryLanguage.Japanese), dictionaryTerm("「食べました。」"))
        assertEquals(DictionaryTerm("ゲーム", DictionaryLanguage.Japanese), dictionaryTerm("ｹﾞｰﾑ？"))
        assertEquals(DictionaryTerm("hang on", DictionaryLanguage.English), dictionaryTerm("  Hang   on!"))
        assertNull(dictionaryTerm("?! … 123"))
    }

    @Test
    fun englishSuffixesKeepExactFormFirstAndHandleCommonInflections() {
        assertEquals("steadied", englishDictionaryForms("steadied").first())
        listOf(
            "steadied" to "steady",
            "running" to "run",
            "classes" to "class",
            "wives" to "wife",
            "ice creams" to "ice cream",
        ).forEach { (word, lemma) -> assertTrue(lemma in englishDictionaryForms(word), word) }
    }

    @Test
    fun japaneseCandidatesCoverPoliteNegativePastAndAdjectiveForms() {
        listOf(
            "食べました" to "食べる",
            "書きません" to "書く",
            "行った" to "行く",
            "読んで" to "読む",
            "話さなかった" to "話す",
            "勉強しました" to "勉強する",
            "高くなかった" to "高い",
            "高くて" to "高い",
        ).forEach { (word, lemma) ->
            assertEquals(word, japaneseDictionaryForms(word).first())
            assertTrue(lemma in japaneseDictionaryForms(word), word)
        }
    }

    @Test
    fun `the script decides for kana, hangul and other alphabets, whatever the book says`() {
        assertEquals(DictionaryTerm("ひらがな", DictionaryLanguage.Japanese), dictionaryTerm("ひらがな", "zh"))
        assertEquals(DictionaryTerm("食べる", DictionaryLanguage.Japanese), dictionaryTerm("食べる", "ko"))
        assertEquals(DictionaryTerm("학교에서", null, "ko"), dictionaryTerm("학교에서 만났다", "ja"))
        assertEquals(DictionaryTerm("книга", null, null), dictionaryTerm("«книга»", "ru"))
        assertEquals(DictionaryTerm("〆切", DictionaryLanguage.Japanese), dictionaryTerm("〆切", "ja"))
        // The first word wins in mixed text.
        assertEquals(DictionaryLanguage.English, dictionaryTerm("hello 世界", "zh")?.language)
        assertEquals("世界", dictionaryTerm("世界 hello", "ja")?.value)
    }

    @Test
    fun `the book decides for kanji alone and for Latin letters`() {
        assertEquals(DictionaryTerm("図書館", DictionaryLanguage.Japanese), dictionaryTerm("図書館", "ja"))
        assertEquals(DictionaryTerm("朋友", DictionaryLanguage.Japanese, "zh"), dictionaryTerm("朋友", "zh-CN"))
        assertEquals(DictionaryTerm("學校", DictionaryLanguage.Japanese, "ko"), dictionaryTerm("學校", "ko"))
        assertEquals(DictionaryTerm("gift", DictionaryLanguage.English, "de"), dictionaryTerm("Gift", "de"))
        assertEquals(DictionaryTerm("cão", DictionaryLanguage.English, "pt"), dictionaryTerm("Cão", "pt_BR"))
        assertTrue(dictionaryTerm("朋友", "zh")!!.isBorrowed)
        assertFalse(dictionaryTerm("図書館", "ja")!!.isBorrowed)
        assertFalse(dictionaryTerm("학교")!!.isBorrowed)
    }

    @Test
    fun `an unknown book language falls back to Japanese for kanji and English for Latin letters`() {
        for (language in listOf(null, "", "all", "other", "en")) {
            assertEquals(DictionaryTerm("図書館", DictionaryLanguage.Japanese), dictionaryTerm("図書館", language))
            assertEquals(DictionaryTerm("book", DictionaryLanguage.English), dictionaryTerm("book", language))
        }
        assertEquals(DictionaryTerm("hello", DictionaryLanguage.English), dictionaryTerm("hello", "ja"))
    }

    @Test
    fun `chapter text names its language`() {
        val chinese = "图书馆很安静，她打开了一本旧书，慢慢地读了起来，窗外下着雨。"
        assertEquals("ja", chapterScriptLanguage("<p>朝の図書館は静かだった。彼女は古い本を開いた。</p>"))
        assertEquals("ko", chapterScriptLanguage("<p>도서관(圖書館)은 조용했다.</p>"))
        assertEquals("zh", chapterScriptLanguage("<p>$chinese</p>"))
        assertEquals("zh", chapterScriptLanguage(chinese + "約翰・史密斯說の。"))
        assertNull(chapterScriptLanguage("<h1>第一章</h1>"))
        assertNull(chapterScriptLanguage("The library was quiet. 图书馆"))
        assertNull(chapterScriptLanguage(""))
    }

    @Test
    fun `each chapter keeps its own hint and a reload replaces it`() {
        val hints = ChapterScriptHints()
        hints.record(1, "朝の図書館は静かだった。")
        hints.record(2, "도서관은 조용했다.")
        assertEquals("ja", hints.forChapter(1))
        assertEquals("ko", hints.forChapter(2))
        assertNull(hints.forChapter(3))
        assertNull(hints.forChapter(null))
        hints.record(1, "The library was quiet.")
        assertNull(hints.forChapter(1))
    }
}
