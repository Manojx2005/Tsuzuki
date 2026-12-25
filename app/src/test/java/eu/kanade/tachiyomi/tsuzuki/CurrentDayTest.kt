package eu.kanade.tachiyomi.tsuzuki

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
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

    @Test
    fun `minutes of today start again on a new day`() = runTest {
        val monday = LocalDate.of(2026, 11, 2)
        val readingDays = ReadingDays(InMemoryPreferenceStore()).apply {
            add(monday, 40 * 60_000L)
            add(monday.plusDays(1), 90_000L)
        }

        readingDays.minutesToday(flowOf(monday, monday.plusDays(1), monday.plusDays(2))).last() shouldBe 0
        readingDays.minutesToday(flowOf(monday.plusDays(1))).last() shouldBe 1
    }
}
