package eu.kanade.tachiyomi.tsuzuki.tts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class KokoroLexiconExtrasTest {
    private val lexicon = mapOf(
        "cheeky" to "ʧ ˈ i k i",
        "annoying" to "ə n ˈ Y ɪ ŋ",
        "convulse" to "k ə n v ˈ ʌ l s",
        "walk" to "w ˈ ɔ k",
        "stop" to "s t ˈ ɑ p",
        "cat" to "k ˈ æ t",
        "kiss" to "k ˈ ɪ s",
        "dark" to "d ˈ ɑ ɹ k",
    )

    private fun entry(word: String) = KokoroLexiconExtras.entry(word) { lexicon[it] }

    @Test
    fun `word forms come from the known base word`() {
        assertEquals("cheekily ʧ ˈ i k ə l i", entry("cheekily"))
        assertEquals("annoyingly ə n ˈ Y ɪ ŋ l i", entry("annoyingly"))
        assertEquals("convulsed k ə n v ˈ ʌ l s t", entry("convulsed"))
        assertEquals("stopped s t ˈ ɑ p t", entry("stopped"))
        assertEquals("walking w ˈ ɔ k ɪ ŋ", entry("walking"))
        assertEquals("kisses k ˈ ɪ s ɪ z", entry("kisses"))
        assertEquals("cat's k ˈ æ t s", entry("cat's"))
        assertEquals("darkness d ˈ ɑ ɹ k n ə s", entry("darkness"))
    }

    @Test
    fun `names are read from their spelling with first-syllable stress`() {
        assertEquals("zorian z ˈ ɔ ɹ i ə n", entry("zorian"))
        assertEquals("zorian's z ˈ ɔ ɹ i ə n z", entry("zorian's"))
        assertEquals("barov b ˈ ɑ ɹ ɑ v", entry("barov"))
        assertEquals("anna ˈ æ n n ə", entry("anna"))
        // No base word: the ending still reads as an ending on the spelled stem.
        assertEquals("pummeled p ˈ ʌ m m ɛ l d", entry("pummeled"))
    }

    @Test
    fun `nothing is made for text that is not a word`() {
        assertNull(entry("x"))
        assertNull(entry("brr"))
        assertNull(entry("café"))
    }

    @Test
    fun `unknown words are found after compounds and numbers are handled`() {
        val words = setOf("the", "king", "of", "gray", "castle", "zorian")
        assertEquals(listOf("barov"), kokoroUnknownWords("Barov, the king of Graycastle", words))
        assertEquals(emptyList<String>(), kokoroUnknownWords("Zorian", words))
        assertEquals(emptyList<String>(), kokoroUnknownWords("https://example.com", words))
    }
}
