package eu.kanade.presentation.tsuzuki.details

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PeopleNamesTest {
    @Test
    fun `loose commas and page whitespace go`() {
        assertEquals("天运老猫", "\n   天运老猫   \n ,  ".tidyPeopleNames())
        assertEquals("Mirelle Vance, Ann Lee", "Mirelle  Vance ,\n Ann Lee, Mirelle Vance".tidyPeopleNames())
    }

    @Test
    fun `nothing left means unknown`() {
        assertNull(" , \n".tidyPeopleNames())
    }
}
