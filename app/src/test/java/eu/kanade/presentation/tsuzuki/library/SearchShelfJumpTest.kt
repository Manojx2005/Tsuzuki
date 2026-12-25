package eu.kanade.presentation.tsuzuki.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SearchShelfJumpTest {

    @Test
    fun `a search stays on a shelf that has a match`() {
        shelfWithMatches(listOf(3, 1, 0), open = 1) shouldBe null
    }

    @Test
    fun `an empty shelf gives way to the first one with a match`() {
        shelfWithMatches(listOf(0, 0, 2, 5), open = 1) shouldBe 2
        shelfWithMatches(listOf(1, 0, 2), open = 1) shouldBe 0
    }

    @Test
    fun `without any match nothing moves`() {
        shelfWithMatches(listOf(0, 0), open = 1) shouldBe null
        shelfWithMatches(emptyList(), open = 0) shouldBe null
    }
}
