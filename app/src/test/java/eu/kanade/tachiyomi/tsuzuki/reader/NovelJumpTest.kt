package eu.kanade.tachiyomi.tsuzuki.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NovelJumpTest {

    private val jump = NovelJump()

    private fun maySave(percent: Int, saved: Int, chapter: Long? = 1) = jump.maySave(chapter, percent, saved, 10)

    @Test
    fun `a sudden step back without a choice is not saved`() {
        maySave(0, 45) shouldBe false
        maySave(35, 45) shouldBe true
        maySave(80, 45) shouldBe true
    }

    @Test
    fun `Top is saved, also after scrolling on a little`() {
        jump.chose(1, 0)
        maySave(12, 45) shouldBe true
    }

    @Test
    fun `the choice counts once`() {
        jump.chose(1, 20)
        maySave(20, 80) shouldBe true
        maySave(0, 20) shouldBe false
    }

    @Test
    fun `a false zero after a step back on the slider is not saved`() {
        jump.chose(1, 40)
        maySave(0, 80) shouldBe false
        maySave(40, 80) shouldBe true
    }

    @Test
    fun `another chapter is not affected`() {
        jump.chose(1, 0)
        maySave(0, 45, chapter = 2) shouldBe false
        maySave(0, 45) shouldBe true
        jump.chose(null, 0)
        maySave(0, 45, chapter = null) shouldBe false
    }
}
