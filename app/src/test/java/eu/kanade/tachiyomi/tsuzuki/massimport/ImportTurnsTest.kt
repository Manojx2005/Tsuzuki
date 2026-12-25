package eu.kanade.tachiyomi.tsuzuki.massimport

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ImportTurnsTest {

    private val turns = ImportTurns()

    @Test
    fun `a worker that nobody replaced keeps its batch`() {
        val turn = turns.current("a")

        turns.isStill("a", turn) shouldBe true
    }

    @Test
    fun `a worker that is still stopping loses the batch to the one a resume started`() {
        val old = turns.current("a")

        turns.next("a")

        turns.isStill("a", old) shouldBe false
        turns.isStill("a", turns.current("a")) shouldBe true
    }

    @Test
    fun `a resume of one batch leaves the others alone`() {
        val other = turns.current("b")

        turns.next("a")

        turns.isStill("b", other) shouldBe true
    }
}
