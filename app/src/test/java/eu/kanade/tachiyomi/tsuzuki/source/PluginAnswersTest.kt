package eu.kanade.tachiyomi.tsuzuki.source

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId

class PluginAnswersTest {

    @Test
    fun `null is no text and a list is joined`() {
        val answer = Json.parseToJsonElement("""{"a":null,"b":["x","y"],"c":"z","d":5,"e":{}}""").jsonObject

        listOf("a", "b", "c", "d", "e", "f").map(answer::text) shouldBe listOf(null, "x, y", "z", "5", null, null)
    }

    @Test
    fun `a page without a chapter list is an error, an empty list is not`() {
        fun chapters(json: String) = chaptersOfPage(Json.parseToJsonElement(json), 2).size

        chapters("""{"chapters":[{}]}""") shouldBe 1
        chapters("[]") shouldBe 0
        shouldThrow<IllegalStateException> { chapters("null") }
        shouldThrow<IllegalStateException> { chapters("""{"chapters":null}""") }
    }

    @Test
    fun `text can't end the JavaScript it is put in`() {
        escapeJs("it's\n\\") shouldBe "it\\'s\\n\\\\"
    }

    @Test
    fun `dates are read in the forms that plugins use`() {
        val day = LocalDate.of(2025, 12, 25).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        listOf("2025-12-25", "12/25/2025", "25/12/2025", "December 25, 2025", "Dec 25, 2025", "25 Dec 2025")
            .forEach { pluginDate(it) shouldBe day }
        pluginDate("2025-12-25T00:00:00Z") shouldBe 1_766_620_800_000
        pluginDate("2025-12-25T02:00:00+02:00") shouldBe 1_766_620_800_000
        pluginDate("2025-12-25T00:00:00") shouldBe day
        pluginDate("1766620800") shouldBe 1_766_620_800_000
        pluginDate("1766620800000") shouldBe 1_766_620_800_000
    }

    @Test
    fun `how long ago is counted from now`() {
        pluginDate("3 days ago", now = 300_000_000) shouldBe 300_000_000 - 3 * 86_400_000
        pluginDate("5 mins ago", now = 300_000_000) shouldBe 300_000_000 - 5 * 60_000
    }

    @Test
    fun `what is not a date is 0`() {
        listOf("", "Today", "null", "42").forEach { pluginDate(it) shouldBe 0 }
    }
}
