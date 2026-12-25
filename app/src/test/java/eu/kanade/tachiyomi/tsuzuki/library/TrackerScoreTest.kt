package eu.kanade.tachiyomi.tsuzuki.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TrackerScoreTest {

    @Test
    fun `a book tracked only where you are signed out has no score`() {
        meanScore(emptyList()) shouldBe null
    }

    @Test
    fun `scores of several trackers are averaged`() {
        meanScore(listOf(6.0, 9.0)) shouldBe 7.5
    }
}
