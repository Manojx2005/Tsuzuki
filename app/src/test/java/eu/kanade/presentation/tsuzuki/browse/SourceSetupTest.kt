package eu.kanade.presentation.tsuzuki.browse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SourceSetupTest {
    @Test
    fun `a configured list makes the catalogue available before installing any sources`() {
        assertEquals(SourceSetupStage.ADD_LIST, sourceSetupStage(0, false))
        assertEquals(SourceSetupStage.CHOOSE_SOURCES, sourceSetupStage(1, false))
        assertEquals(SourceSetupStage.READY, sourceSetupStage(1, true))
    }

    @Test
    fun `a source installed outside a list still opens normal browsing`() {
        assertEquals(SourceSetupStage.READY, sourceSetupStage(0, true))
    }

    @Test
    fun `installation opens on the device language when present and all languages otherwise`() {
        assertEquals("ja", initialSourceLanguage("ja", setOf("en", "ja")))
        assertNull(initialSourceLanguage("ja", setOf("en", "es")))
    }
}
