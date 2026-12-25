package eu.kanade.tachiyomi.tsuzuki.anime.player

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class AnimeHiddenLabelsTest {
    private val labelled = listOf(200f, 150f, 120f)

    @Test
    fun everyLabelStaysWhileTheRowFits() {
        assertEquals(0, animeHiddenLabels(700f, 700f, labelled))
    }

    @Test
    fun onlyAsManyLabelsGoAsTheWidthNeeds() {
        assertEquals(1, animeHiddenLabels(700f, 852f, labelled))
        assertEquals(2, animeHiddenLabels(700f, 853f, labelled))
        assertEquals(3, animeHiddenLabels(700f, 1026f, labelled))
    }

    @Test
    fun aRowTooWideEvenWithIconsHasToScroll() {
        assertNull(animeHiddenLabels(700f, 1027f, labelled))
    }
}
