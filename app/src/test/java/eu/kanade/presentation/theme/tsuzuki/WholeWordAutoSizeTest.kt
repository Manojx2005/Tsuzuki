package eu.kanade.presentation.theme.tsuzuki

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WholeWordAutoSizeTest {
    @Test
    fun `a line that starts inside a word splits it`() {
        assertTrue(splitsWord("REINCARNATION OF", 8))
    }

    @Test
    fun `lines that start at a word or after a hyphen do not`() {
        assertFalse(splitsWord("REINCARNATION OF", 14))
        assertFalse(splitsWord("SPIDER-MAN", 7))
        assertFalse(splitsWord("OF", 0))
    }

    @Test
    fun `Japanese may break anywhere`() {
        assertFalse(splitsWord("転生したらスライム", 4))
    }

    @Test
    fun `a last line that shows only part of its one word is too narrow`() {
        val label = "ZUR BIBLIOTHEK"
        assertTrue(cutsOnlyWord(label, lineStart = 4, visibleEnd = 13))
        assertFalse(cutsOnlyWord(label, lineStart = 4, visibleEnd = 14))
    }

    @Test
    fun `a long title may end in the middle of its last line`() {
        val title = "THE LONG STORY OF A SPIDER"
        assertFalse(cutsOnlyWord(title, lineStart = 9, visibleEnd = 22))
        assertFalse(cutsOnlyWord("転生したらスライムだった件", lineStart = 5, visibleEnd = 9))
    }

    @Test
    fun `a tile shows the short word only where the full text is too long`() {
        assertEquals("Add to library", tileLabel("Add to library", "Add"))
        assertEquals("Hinzufügen", tileLabel("Zur Bibliothek hinzufügen", "Hinzufügen"))
        assertEquals("In der Bibliothek", tileLabel("In der Bibliothek", null))
    }
}
