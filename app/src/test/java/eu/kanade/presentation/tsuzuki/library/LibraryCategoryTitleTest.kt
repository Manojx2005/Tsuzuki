package eu.kanade.presentation.tsuzuki.library

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LibraryCategoryTitleTest {

    @Test
    fun `the title names the open category`() {
        assertEquals("Reading", libraryTitleText("Library", listOf("Default", "Reading"), 1, onlyDefault = false))
        assertEquals("Default", libraryTitleText("Library", listOf("Default", "Reading"), 0, onlyDefault = false))
        // One category of the reader's own still has a name worth showing.
        assertEquals("Reading", libraryTitleText("Library", listOf("Reading"), 0, onlyDefault = false))
    }

    @Test
    fun `the title stays Library without categories`() {
        assertEquals("Library", libraryTitleText("Library", listOf("Default"), 0, onlyDefault = true))
        assertEquals("Library", libraryTitleText("Library", emptyList(), 0, onlyDefault = false))
        // The open page can be past the end for a moment while categories load or are deleted.
        assertEquals("Library", libraryTitleText("Library", listOf("Default", "Reading"), 5, onlyDefault = false))
    }

    @Test
    fun `a sideways swipe moves one category and stops at the ends`() {
        assertEquals(1, swipedCategory(selected = 0, count = 3, dragged = -200f, threshold = 100f))
        assertEquals(1, swipedCategory(selected = 2, count = 3, dragged = 200f, threshold = 100f))
        assertNull(swipedCategory(selected = 0, count = 3, dragged = 200f, threshold = 100f))
        assertNull(swipedCategory(selected = 2, count = 3, dragged = -200f, threshold = 100f))
        assertNull(swipedCategory(selected = 1, count = 3, dragged = -99f, threshold = 100f))
    }
}
