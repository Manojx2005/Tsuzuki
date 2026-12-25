package eu.kanade.tachiyomi.tsuzuki

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.LocalDate

class CurrentDayTest {

    @Test
    fun `a screen that stays open past midnight gets the new day, once`() = runTest {
        val monday = LocalDate.of(2026, 11, 2)
        var today = monday
        val seen = mutableListOf<LocalDate>()
        backgroundScope.launch { currentDays { today }.toList(seen) }

        advanceTimeBy(150_000)
        seen shouldBe listOf(monday)

        today = monday.plusDays(1)
        advanceTimeBy(150_000)
        seen shouldBe listOf(monday, monday.plusDays(1))
    }
}
