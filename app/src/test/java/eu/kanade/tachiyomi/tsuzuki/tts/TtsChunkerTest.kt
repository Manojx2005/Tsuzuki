package eu.kanade.tachiyomi.tsuzuki.tts

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TtsChunkerTest {

    private val text = "The road was long. The rain came down.\n\uFFFC\n" +
        "She looked \uFFFC at the old map. Then she left."

    private fun neural(text: String, silent: Set<Int> = emptySet()) = TtsChunker.plan(text, true, 0, silent)
    private fun phone(text: String, silent: Set<Int> = emptySet()) = TtsChunker.plan(text, false, 4000, silent)

    private fun ChunkPlan.shouldPointInto(text: String) = chunks.forEachIndexed { index, chunk ->
        text.startsWith(chunk, startOffsets[index]) shouldBe true
    }

    @Test
    fun `a picture is a chunk of its own for both voices`() {
        neural(text).chunks.shouldContainExactly(
            "The road was long.",
            "The rain came down.",
            "\uFFFC",
            "She looked ",
            "\uFFFC",
            " at the old map.",
            "Then she left.",
        )
        neural(text).paragraphIndexes shouldBe listOf(0, 0, 1, 2, 2, 2, 2)
        phone(text).chunks.shouldContainExactly(
            "The road was long. The rain came down.",
            "\uFFFC",
            "She looked ",
            "\uFFFC",
            " at the old map. Then she left.",
        )
        neural(text).shouldPointInto(text)
        phone(text).shouldPointInto(text)
    }

    @Test
    fun `a picture that did not load gets no chunk and changes nothing around it`() {
        val first = text.indexOf('\uFFFC')
        val plan = neural(text, setOf(first))
        plan.chunks shouldBe neural(text).chunks.filterIndexed { index, _ -> index != 2 }
        plan.startOffsets[3] shouldBe text.lastIndexOf('\uFFFC')
        plan.shouldPointInto(text)
        neural("\uFFFC", setOf(0)).chunks shouldBe emptyList()
        phone("\uFFFC", setOf(0)).chunks shouldBe emptyList()
    }

    @Test
    fun `the voice gets a word where the text keeps the picture`() {
        kokoroText(neural(text).chunks).filter { it == "Picture" }.size shouldBe 2
        kokoroText(neural(text).chunks).size shouldBe neural(text).chunks.size
        spokenText("a \uFFFC b") { "Bild" } shouldBe "a Bild b"
        spokenText("no picture") { error("not needed") } shouldBe "no picture"
    }

    @Test
    fun `reading from a line starts at the sentence that holds it`() {
        val rain = text.indexOf("The rain")
        TtsChunker.sentenceStart(text, text.indexOf("came")) shouldBe rain
        TtsChunker.sentenceStart(text, rain) shouldBe rain
        TtsChunker.sentenceStart(text, text.indexOf("long")) shouldBe 0
        TtsChunker.sentenceStart(text, text.indexOf("she left")) shouldBe text.indexOf("Then")
        TtsChunker.sentenceStart(text, text.indexOf('\uFFFC')) shouldBe text.indexOf('\uFFFC')
    }

    @Test
    fun `Japanese and Chinese sentences are found without spaces`() {
        fun from(text: String, at: String) = text.substring(TtsChunker.sentenceStart(text, text.indexOf(at)))

        val japanese = "雨が降った。道は長かった！　彼女は地図を見た。"
        from(japanese, "長") shouldBe "道は長かった！　彼女は地図を見た。"
        from(japanese, "地図") shouldBe "彼女は地図を見た。"
        from(japanese, "降") shouldBe japanese
        from(japanese, "。") shouldBe japanese
        from("前の文。「もう行くの？」と彼は言った。次の文。", "言った") shouldBe "「もう行くの？」と彼は言った。次の文。"
        from("「行こう！」「待って。」彼は笑った。", "笑") shouldBe "彼は笑った。"
        from("他走了。她说：“好。”然后笑了。", "笑") shouldBe "然后笑了。"

        val (plan, index) = TtsChunker.startingAt(phone(japanese), TtsChunker.sentenceStart(japanese, 8))
        plan.chunks[index] shouldBe "道は長かった！　彼女は地図を見た。"
    }

    @Test
    fun `Kokoro starts with the whole sentence`() {
        val plan = neural(text)
        val (same, index) = TtsChunker.startingAt(plan, text.indexOf("The rain"))
        same shouldBe plan
        same.chunks[index] shouldBe "The rain came down."
    }

    @Test
    fun `a phone voice's paragraph is cut in two at the sentence`() {
        val (plan, index) = TtsChunker.startingAt(phone(text), text.indexOf("The rain"))
        plan.chunks[index] shouldBe "The rain came down."
        plan.chunks[index - 1] shouldBe "The road was long. "
        plan.paragraphIndexes shouldBe listOf(0, 0, 1, 2, 2, 2)
        plan.shouldPointInto(text)

        val whole = phone(text)
        TtsChunker.startingAt(whole, 0) shouldBe (whole to 0)
    }

    @Test
    fun `a line without words starts at the next chunk`() {
        val picture = text.indexOf('\uFFFC')
        val (plan, index) = TtsChunker.startingAt(phone(text, setOf(picture)), picture)
        plan.chunks[index] shouldBe "She looked "
    }

    @Test
    fun `a sentence too long for one Kokoro chunk is still read from its start`() {
        val long = "Short one here. " + "word ".repeat(80).trim() + " end. Last one here."
        val offset = TtsChunker.sentenceStart(long, long.indexOf("end."))
        val (plan, index) = TtsChunker.startingAt(neural(long), offset)
        plan.startOffsets[index] shouldBe long.indexOf("word")
    }
}
