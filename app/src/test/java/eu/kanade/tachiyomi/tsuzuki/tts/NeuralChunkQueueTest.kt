package eu.kanade.tachiyomi.tsuzuki.tts

import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.TtsTextUtils
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NeuralChunkQueueTest {
    @Test
    fun `keeps synthesizing ahead while audio plays`() = runTest {
        val synthesized = mutableListOf<String>()
        val started = mutableListOf<Int>()
        val completed = mutableListOf<Int>()
        val firstPlayed = CompletableDeferred<Unit>()
        val job = launch {
            playNeuralChunks(
                listOf("one", "two", "three"),
                firstIndex = 4,
                synthesize = {
                    synthesized.add(it)
                    it
                },
                play = { if (it == "one") firstPlayed.await() },
                onStart = { started.add(it) },
                onDone = {},
                onChunkDone = { completed.add(it) },
                onFailure = { _, error -> throw error },
            )
        }
        runCurrent()
        // The producer does not wait for the first audio to finish: up to NEURAL_LOOKAHEAD pieces are ready behind it.
        assertEquals(listOf("one", "two", "three"), synthesized)
        assertEquals(listOf(4), started)
        assertTrue(completed.isEmpty())

        firstPlayed.complete(Unit)
        job.join()
        assertEquals(listOf("one", "two", "three"), synthesized)
        assertEquals(listOf(4, 5, 6), started)
        assertEquals(listOf(4, 5, 6), completed)
    }

    @Test
    fun `cancelled playback drops the queued audio and restart seeks to a new chunk`() = runTest {
        val started = mutableListOf<Int>()
        var completions = 0
        val old = launch {
            playNeuralChunks(
                listOf("old", "prefetched"),
                firstIndex = 0,
                synthesize = { it },
                play = { awaitCancellation() },
                onStart = { started.add(it) },
                onDone = { completions++ },
                onFailure = { _, error -> throw error },
            )
        }
        runCurrent()
        old.cancelAndJoin()
        playNeuralChunks(
            listOf("seek target"),
            firstIndex = 8,
            synthesize = { it },
            play = {},
            onStart = { started.add(it) },
            onDone = { completions++ },
            onFailure = { _, error -> throw error },
        )
        assertEquals(listOf(0, 8), started)
        assertEquals(1, completions)
    }

    @Test
    fun `load and prefetch failures identify the chunk for Android fallback`() = runTest {
        val played = mutableListOf<String>()
        val failures = mutableListOf<Int>()
        for (chunks in listOf(listOf("missing"), listOf("available", "missing"))) {
            playNeuralChunks(
                chunks,
                firstIndex = 4,
                synthesize = {
                    check(it != "missing")
                    it
                },
                play = { played.add(it) },
                onStart = {},
                onDone = { error("Unexpected completion") },
                onFailure = { index, _ -> failures.add(index) },
            )
        }
        assertEquals(listOf("available"), played)
        assertEquals(listOf(4, 5), failures)
    }

    @Test
    fun `neural chunks keep the length limit without splitting a surrogate pair`() {
        val input = "a".repeat(179) + "😀" + "b".repeat(30) + " end"
        val chunks = TtsTextUtils.splitTextForTts(input, NeuralTtsProtocol.CHUNK_LENGTH, allowLongWords = false)
        assertEquals(179, chunks.first().length)
        assertTrue(chunks[1].startsWith("😀"))
        assertTrue(chunks.all { it.length <= NeuralTtsProtocol.CHUNK_LENGTH })
        assertTrue(TtsTextUtils.splitTextForTts(input, NeuralTtsProtocol.CHUNK_LENGTH).first().length > 180)
    }

    @Test
    fun `every chunk is played sentence by sentence`() = runTest {
        val synthesized = mutableListOf<String>()
        val started = mutableListOf<Int>()
        val completed = mutableListOf<Int>()
        val played = mutableListOf<String>()
        val firstChunk = "The morning began quietly. Nobody spoke until the bell rang!"
        playNeuralChunks(
            listOf(firstChunk, "Second chunk. Stays whole."),
            firstIndex = 3,
            synthesize = {
                synthesized.add(it)
                it
            },
            play = { played.add(it) },
            onStart = { started.add(it) },
            onDone = {},
            onChunkDone = { completed.add(it) },
            onFailure = { _, error -> throw error },
        )
        assertEquals(
            listOf(
                "The morning began quietly.",
                "Nobody spoke until the bell rang!",
                "Second chunk.",
                "Stays whole.",
            ),
            synthesized,
        )
        assertEquals(synthesized, played)
        // One start and one completion per chunk, not per piece.
        assertEquals(listOf(3, 4), started)
        assertEquals(listOf(3, 4), completed)
        assertEquals(null, splitFirstSentence("No boundary here at all"))
        assertEquals(null, splitFirstSentence("Only one sentence."))
        assertEquals(null, splitFirstSentence("Mr. A"))
    }

    @Test
    fun `a chunk the pack cannot speak stops playback and is reported without a failure`() = runTest {
        val synthesized = mutableListOf<String>()
        val started = mutableListOf<Int>()
        val completed = mutableListOf<Int>()
        val uncovered = mutableListOf<Int>()
        playNeuralChunks(
            listOf("covered", "UNKNOWN name", "never reached"),
            firstIndex = 10,
            synthesize = {
                synthesized.add(it)
                it
            },
            covered = { it != "UNKNOWN name" },
            play = {},
            onStart = { started.add(it) },
            onDone = { error("The chapter did not finish") },
            onChunkDone = { completed.add(it) },
            onUncovered = { uncovered.add(it) },
            onFailure = { _, error -> throw error },
        )
        assertEquals(listOf("covered"), synthesized)
        assertEquals(listOf(10), started)
        assertEquals(listOf(10), completed)
        assertEquals(listOf(11), uncovered)
    }

    @Test
    fun `an uncovered first chunk plays nothing from that chunk`() = runTest {
        val uncovered = mutableListOf<Int>()
        playNeuralChunks<String>(
            listOf("An uncovered first sentence. And a second one."),
            firstIndex = 2,
            synthesize = { error("must not synthesize") },
            covered = { false },
            play = { error("must not play") },
            onStart = { error("must not start") },
            onDone = {},
            onUncovered = { uncovered.add(it) },
            onFailure = { _, error -> throw error },
        )
        assertEquals(listOf(2), uncovered)
    }

    @Test
    fun `after a phone-voice chunk the next chunk's first piece is prepared, exactly as the next request plays it`() {
        val chunks = listOf("Chapter 1, paragraph 1.", "The signal lights lined the shore. The crew watched.", "Short")
        val split = nextNeuralPrefetch(chunks, uncoveredOffset = 0)
        assertEquals(chunks[1] to "The signal lights lined the shore.", split)
        assertEquals(split!!.second, splitFirstSentence(chunks[1])!!.first)
        assertEquals(chunks[2] to "Short", nextNeuralPrefetch(chunks, uncoveredOffset = 1))
        assertEquals(null, nextNeuralPrefetch(chunks, uncoveredOffset = 2))
    }

    @Test
    fun `a paragraph is cut into sentences and short tails stay with their sentence`() {
        assertEquals(
            // "He waited." is under 12 characters, so it rides with the next sentence.
            listOf("He waited. Rain hit the glass all night!", "Then, morning came."),
            neuralPieces("He waited. Rain hit the glass all night! Then, morning came."),
        )
        assertEquals(listOf("Mr. A went home."), neuralPieces("Mr. A went home."))
        assertEquals(listOf("No boundary here"), neuralPieces("No boundary here"))
    }

    @Test
    fun `prefetch and playback start a long line at the same clause boundary`() {
        val opening = "When the lights along the shore grew dim,"
        val rest = "the people who had waited on the pier began walking down the road in silence."
        val line = "$opening $rest"
        assertEquals(listOf(opening, rest), neuralPieces(line, opening = true))
        assertEquals(line to opening, nextNeuralPrefetch(listOf("Chapter 1", line), 0))
    }

    @Test
    fun `only the opening piece of a request is cut at a clause`() {
        val long = "When the lights along the shore grew dim, the people who had waited on the pier began walking slowly home."
        val line = "$long $long"
        assertEquals(listOf(long, long), neuralPieces(line))
        assertEquals(3, neuralPieces(line, opening = true).size)
    }

    @Test
    fun `a synthesis failure is reported at its chunk after the earlier audio plays`() = runTest {
        val played = mutableListOf<String>()
        val failures = mutableListOf<Int>()
        playNeuralChunks(
            listOf("First chunk is fine.", "Broken here."),
            firstIndex = 7,
            synthesize = {
                check(it != "Broken here.")
                it
            },
            play = { played.add(it) },
            onStart = {},
            onDone = { error("Unexpected completion") },
            onFailure = { index, _ -> failures.add(index) },
        )
        assertEquals(listOf("First chunk is fine."), played)
        assertEquals(listOf(8), failures)
    }
}
