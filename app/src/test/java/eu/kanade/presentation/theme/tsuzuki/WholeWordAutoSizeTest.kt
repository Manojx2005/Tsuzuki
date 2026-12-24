package eu.kanade.presentation.theme.tsuzuki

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
}
