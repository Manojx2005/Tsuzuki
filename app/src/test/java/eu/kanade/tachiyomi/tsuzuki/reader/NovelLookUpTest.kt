package eu.kanade.tachiyomi.tsuzuki.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NovelLookUpTest {

    private val lookUp = NovelLookUp()
    private val origin = NovelPlace(chapterId = 7, fraction = 0.4f, offset = 1_200)

    @Test
    fun `only the first link sets the place to return to`() {
        lookUp.follow(origin) shouldBe true
        lookUp.landed(0f)
        lookUp.follow(NovelPlace(chapterId = 9, fraction = 0f)) shouldBe false
        lookUp.origin.value shouldBe origin
    }

    @Test
    fun `two screens of reading on from where the link led end the look-up`() {
        lookUp.follow(origin)
        lookUp.landed(10f)
        lookUp.movedTo(11.9f) shouldBe false
        lookUp.isActive shouldBe true
        lookUp.movedTo(12f) shouldBe true
        lookUp.isActive shouldBe false
        lookUp.movedTo(20f) shouldBe false
    }

    @Test
    fun `looking around above the place is not reading on`() {
        lookUp.follow(origin)
        lookUp.landed(10f)
        lookUp.movedTo(6f) shouldBe false
        lookUp.movedTo(10.5f) shouldBe false
        lookUp.isActive shouldBe true
    }

    @Test
    fun `the first position counts as the start when the landing is not known`() {
        lookUp.follow(origin)
        lookUp.landed(null)
        lookUp.movedTo(30f) shouldBe false
        lookUp.movedTo(32f) shouldBe true
    }

    @Test
    fun `a second link starts the count again`() {
        lookUp.follow(origin)
        lookUp.landed(0f)
        lookUp.movedTo(1.5f)
        lookUp.follow(NovelPlace(chapterId = 9, fraction = 0.1f))
        lookUp.landed(1.5f)
        lookUp.movedTo(3f) shouldBe false
        lookUp.isActive shouldBe true
    }

    @Test
    fun `after coming back, the next link sets a new place`() {
        lookUp.follow(origin)
        lookUp.end()
        lookUp.isActive shouldBe false
        val next = NovelPlace(chapterId = 8, fraction = 0.9f)
        lookUp.follow(next) shouldBe true
        lookUp.origin.value shouldBe next
    }
}
