package eu.kanade.tachiyomi.tsuzuki.tts

import eu.kanade.tachiyomi.tsuzuki.reader.PICTURE_CHAR
import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.TtsTextUtils

/** A chapter cut into speakable chunks, with where each chunk sits in the source text. */
internal class ChunkPlan(
    val chunks: List<String>,
    val paragraphIndexes: List<Int>,
    val startOffsets: List<Int>,
    val paragraphs: List<String>,
    /** True when the chunks were cut for the neural worker (at most [NeuralTtsProtocol.CHUNK_LENGTH] characters). */
    val forNeural: Boolean,
)

/** Closing quotes belong to the sentence; it goes on after them with "と" or "って" (「…。」と言った). */
private val SPACELESS_SENTENCE_END = Regex("[。！？]++(?:[」』”’）】〉》]++(?!と|って)|(?![」』”’）】〉》]))")

internal object TtsChunker {
    /** [paragraph] cut after each sentence ([splitFirstSentence], the same rule Kokoro's pieces use). */
    private fun sentences(paragraph: String): List<String> {
        val out = mutableListOf<String>()
        var rest = paragraph
        while (true) {
            val (sentence, remainder) = splitFirstSentence(rest) ?: break
            out += sentence
            rest = remainder
        }
        if (rest.isNotBlank()) out += rest
        return out
    }

    /**
     * Cut [text] for the neural worker, or for the phone engine whose limit is [phoneMaxLength]. Each picture is a
     * chunk of its own, so the sentences around it stay the same whatever is said for it; [silentPictures] (offsets of
     * the ones that did not load) get none.
     */
    fun plan(
        text: String,
        forNeural: Boolean,
        phoneMaxLength: Int,
        silentPictures: Set<Int> = emptySet(),
    ): ChunkPlan {
        val maxLength = if (forNeural) NeuralTtsProtocol.CHUNK_LENGTH else phoneMaxLength.takeIf { it > 0 } ?: 4000
        val bounds = TtsTextUtils.newlineParagraphBounds(text)
        // The phone voice takes a text of one paragraph as it is.
        val source = if (bounds.size > 1 || (forNeural && bounds.isNotEmpty())) bounds else listOf(0 to text.length)
        val chunks = mutableListOf<String>()
        val paragraphIndexes = mutableListOf<Int>()
        // Char offset per chunk so Spannable-based highlight can locate the right occurrence.
        val offsets = mutableListOf<Int>()
        source.forEachIndexed { paragraphIndex, (start, end) ->
            for ((pieceStart, pieceEnd) in piecesAroundPictures(text, start, end)) {
                if (text[pieceStart] == PICTURE_CHAR && pieceStart in silentPictures) continue
                val piece = text.substring(pieceStart, pieceEnd)
                val cut = if (forNeural) {
                    // One sentence per chunk: a sentence Kokoro cannot say goes to the phone voice alone, not its
                    // paragraph.
                    sentences(piece).flatMap {
                        if (it.length <= maxLength) listOf(it) else TtsTextUtils.splitTextForTts(it, maxLength, false)
                    }
                } else {
                    TtsTextUtils.splitTextForTts(piece, maxLength)
                }
                var searchFrom = pieceStart
                for (chunk in cut) {
                    val found = text.indexOf(chunk, searchFrom)
                    chunks += chunk
                    paragraphIndexes += paragraphIndex
                    offsets += if (found >= 0) found else searchFrom
                    if (found >= 0) searchFrom = found + chunk.length
                }
            }
        }
        val paragraphs = bounds.map { (start, end) -> text.substring(start, end).take(180) }
        return ChunkPlan(chunks, paragraphIndexes, offsets, paragraphs, forNeural)
    }

    /** Pictures and the texts between them, without the blank ones. */
    private fun piecesAroundPictures(text: String, start: Int, end: Int): List<Pair<Int, Int>> {
        val pieces = mutableListOf<Pair<Int, Int>>()
        var from = start
        for (index in start..end) {
            if (index < end && text[index] != PICTURE_CHAR) continue
            if ((from until index).any { !text[it].isWhitespace() }) pieces += from to index
            if (index < end) pieces += index to index + 1
            from = index + 1
        }
        return pieces
    }

    /** The start of the sentence that holds [offset]; [offset] itself when it is between sentences. */
    fun sentenceStart(text: String, offset: Int): Int {
        val (start, end) = TtsTextUtils.newlineParagraphBounds(text)
            .firstOrNull { (start, end) -> offset in start until end } ?: return offset
        val (pieceStart, pieceEnd) = piecesAroundPictures(text, start, end)
            .firstOrNull { (from, to) -> offset in from until to } ?: return offset
        var found = pieceStart
        var searchFrom = pieceStart
        for (sentence in sentences(text.substring(pieceStart, pieceEnd))) {
            val at = text.indexOf(sentence, searchFrom)
            if (at < 0 || at > offset) break
            found = at
            searchFrom = at + sentence.length
        }
        // Japanese and Chinese have no space between sentences, which the rule above asks for.
        val stop = SPACELESS_SENTENCE_END.findAll(text, found).takeWhile { it.range.last < offset }.lastOrNull()
            ?: return found
        val next = stop.range.last + 1
        return (next..offset).first { it == offset || !text[it].isWhitespace() }
    }

    /**
     * [plan] and the chunk to begin with, for reading from [offset]. A phone voice's chunk can be a whole paragraph: it
     * is cut in two there, both halves in the same paragraph.
     */
    fun startingAt(plan: ChunkPlan, offset: Int): Pair<ChunkPlan, Int> {
        val index = plan.startOffsets.indexOfLast { it <= offset }
        if (index < 0) return plan to 0
        val chunk = plan.chunks[index]
        val inside = offset - plan.startOffsets[index]
        if (inside >= chunk.length) return plan to (index + 1).coerceAtMost(plan.chunks.lastIndex)
        if (plan.forNeural || chunk.substring(0, inside).isBlank()) return plan to index
        fun <T> List<T>.cut(first: T, second: T) = subList(0, index) + first + second + subList(index + 1, size)
        val paragraph = plan.paragraphIndexes[index]
        val cut = ChunkPlan(
            chunks = plan.chunks.cut(chunk.substring(0, inside), chunk.substring(inside)),
            paragraphIndexes = plan.paragraphIndexes.cut(paragraph, paragraph),
            startOffsets = plan.startOffsets.cut(plan.startOffsets[index], offset),
            paragraphs = plan.paragraphs,
            forNeural = false,
        )
        return cut to index + 1
    }

    /** The chunk in [new] that contains the text [oldIndex] of [old] started at (clamped to the last chunk). */
    fun remapIndex(old: ChunkPlan, oldIndex: Int, new: ChunkPlan): Int {
        val offset = old.startOffsets.getOrElse(oldIndex) { 0 }
        return new.startOffsets.indexOfLast { it <= offset }.coerceAtLeast(0)
            .coerceAtMost((new.chunks.size - 1).coerceAtLeast(0))
    }
}
