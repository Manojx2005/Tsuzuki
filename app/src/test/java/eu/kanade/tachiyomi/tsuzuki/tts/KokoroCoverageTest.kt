package eu.kanade.tachiyomi.tsuzuki.tts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KokoroCoverageTest {
    private val words = setOf("the", "quiet", "morning", "began", "don't", "cafe")

    @Test
    fun quotedKnownWordsRemainCoveredAfterTheExactNativeInputNormalization() {
        assertTrue(isKokoroTextCovered("\"The quiet morning began.\"") { words })
        assertTrue(isKokoroTextCovered("Don't!") { words })
    }

    @Test
    fun unknownNamesNumbersAndWebAddressesGoToPhoneVoice() {
        assertFalse(isKokoroTextCovered("The Zylvarion morning began.") { words })
        assertFalse(isKokoroTextCovered("The morning began at 12.") { words })
        assertFalse(isKokoroTextCovered("https://the.quiet/morning") { words })
        assertFalse(isKokoroTextCovered("the@quiet") { words })
    }

    @Test
    fun unsupportedScriptsAndAddressesCanHandOffBeforeTheModelLoads() {
        for (text in listOf("猫", "...", "https://example.com", "the@quiet")) {
            assertFalse(isKokoroTextCovered(text) { error("Unexpected model load for $text") })
        }
    }

    @Test
    fun typographyThatTheModelTextNormalizesIsCovered() {
        assertTrue(isKokoroTextCovered("The quiet… morning began…") { words })
        assertTrue(isKokoroTextCovered("Don’t “began”") { words })
        assertTrue(isKokoroTextCovered("The quiet — morning began") { words })
        assertTrue(isKokoroTextCovered("The quiet–morning began") { words })
        assertTrue(isKokoroTextCovered("the quiet - morning") { words })
        assertTrue(isKokoroTextCovered("the quiet-morning began") { words })
        assertTrue(isKokoroTextCovered("café") { words })
        assertTrue(isKokoroTextCovered("café") { words })
        assertTrue(isKokoroTextCovered("'the' morning") { words })
    }

    @Test
    fun theCheckedTextIsExactlyWhatTheRuntimeReceives() {
        assertEquals("the quiet, morning began...", kokoroModelText("the quiet — morning began…"))
        assertEquals("don't began", kokoroModelText("Don’t “began”".lowercase()).trim().replace(Regex(" +"), " "))
        assertEquals("quiet morning", kokoroModelText("quiet-morning"))
        assertTrue(kokoroModelText("naïve “café” — ok…").all { it.code < 128 })
    }

    @Test
    fun unicodeThatCannotBeNormalizedAndUnknownPartsStayUncovered() {
        assertFalse(isKokoroTextCovered("猫") { words })
        assertFalse(isKokoroTextCovered("the/quiet") { words })
        assertFalse(isKokoroTextCovered("quiet-zylvarion") { words })
        assertFalse(isKokoroTextCovered("the 'zylvarion' morning") { words })
        assertFalse(isKokoroTextCovered("...") { words })
        assertFalse(isKokoroTextCovered("…") { words })
    }

    @Test
    fun numbersAreReadAsWordsSoNumberedLinesStayInTheNaturalVoice() {
        assertEquals("chapter one", spellNumbers("chapter 1"))
        assertEquals("ninety percent of his time", spellNumbers("90% of his time"))
        assertEquals("King Wimbledon the third spoke", spellNumbers("King Wimbledon III spoke"))
        assertEquals("I went", spellNumbers("I went"))
        assertEquals("the third prince", spellNumbers("the 3rd prince"))
        assertEquals("the twenty first day", spellNumbers("the 21st day"))
        assertEquals("one thousand two hundred thirty four", spellNumbers("1,234"))
        assertEquals("nineteen ninety", spellNumbers("1990"))
        assertEquals("twenty twenty six", spellNumbers("2026"))
        assertEquals("one thousand five hundred", spellNumbers("1500"))
        assertEquals("v2", spellNumbers("v2"))
        assertEquals("3.5", spellNumbers("3.5"))
        assertTrue(isKokoroTextCovered("Chapter 1") { setOf("chapter", "one") })
    }

    @Test
    fun madeUpCompoundNamesAreReadAsTheirTwoWords() {
        val vocab = setOf("the", "king", "of", "gray", "castle")
        assertTrue(isKokoroTextCovered("The King of Graycastle") { vocab })
        assertEquals("The King of Gray castle", kokoroSpokenText("The King of Graycastle", vocab))
        assertFalse(isKokoroTextCovered("The King of Zylvarion") { vocab })
        assertEquals(listOf("zylvarion"), kokoroMissingWords("The King of Zylvarion", vocab))
    }
}
