package eu.kanade.tachiyomi.tsuzuki.tts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

private val FIRST_SENTENCE = Regex("^(.{12,}?[.!?][\"'”’)\\]]*)\\s+(\\S.*)$", RegexOption.DOT_MATCHES_ALL)

/** Split [chunk] after its first sentence so the first audio is short, or null when it has no useful boundary. */
internal fun splitFirstSentence(chunk: String): Pair<String, String>? =
    FIRST_SENTENCE.matchEntire(chunk)?.let { it.groupValues[1] to it.groupValues[2] }

private class Piece(val offset: Int, val text: String, val first: Boolean, val last: Boolean)

private val CLAUSE_END = Regex("""[,;:]\s+|\s+[—–]\s+""")

private fun splitNeuralPiece(chunk: String): Pair<String, String>? {
    val sentence = splitFirstSentence(chunk)
    if ((sentence?.first ?: chunk).length <= 100) return sentence
    // Start a long sentence at its first substantial pause without cutting a word or adding punctuation.
    val pause = CLAUSE_END.findAll(chunk).firstOrNull { it.range.first in 24..96 } ?: return sentence
    val end = pause.range.last + 1
    if (end == chunk.length) return sentence
    return chunk.substring(0, end).trimEnd() to chunk.substring(end)
}

/** How many finished pieces may wait ahead of the one playing (each is a sentence of audio, a few hundred KB). */
internal const val NEURAL_LOOKAHEAD = 2

/**
 * Spoken pieces of a chunk, split at sentence ends. With [opening] (the first chunk of a request: start, seek or
 * the line after a phone-voice hand-off) a long first sentence also starts at its first substantial pause, so the
 * first audio is short. Later sentences stay whole: the lookahead has them ready, and a cut there would add a
 * pause and a falling tone mid-sentence.
 */
internal fun neuralPieces(chunk: String, opening: Boolean = false): List<String> {
    val pieces = mutableListOf<String>()
    var rest = chunk
    while (true) {
        val split = if (opening && pieces.isEmpty()) splitNeuralPiece(rest) else splitFirstSentence(rest)
        val (sentence, remainder) = split ?: break
        pieces += sentence
        rest = remainder
    }
    pieces += rest
    return pieces
}

/**
 * Plays [chunks] with a producer that keeps synthesizing ahead while audio plays (up to [NEURAL_LOOKAHEAD] finished
 * pieces waiting). Every chunk is played sentence by sentence, so the next paragraph starts with one short sentence
 * that is usually ready already, instead of a whole chunk synthesized after the previous audio ends (KOKORO-GAP,
 * owner 2026-11-22: long silences between paragraphs). A chunk that is not [covered] is never synthesized: playback
 * stops there and [onUncovered] names it so the caller can speak that chunk with the phone voice and resume.
 */
internal suspend fun <Audio : Any> playNeuralChunks(
    chunks: List<String>,
    firstIndex: Int,
    synthesize: suspend (String) -> Audio,
    play: suspend (Audio) -> Unit,
    onStart: (Int) -> Unit,
    onDone: () -> Unit,
    onChunkDone: (Int) -> Unit = {},
    covered: suspend (String) -> Boolean = { true },
    onUncovered: (Int) -> Unit = {},
    onFailure: (Int, Throwable) -> Unit,
) {
    val pieces = buildList {
        chunks.forEachIndexed { offset, chunk ->
            val sentences = neuralPieces(chunk, opening = offset == 0)
            sentences.forEachIndexed { n, text ->
                add(Piece(offset, text, first = n == 0, last = n == sentences.lastIndex))
            }
        }
    }
    var index = firstIndex
    var uncovered: Int? = null
    try {
        coroutineScope {
            // null audio means the chunk is not covered by the voice pack; the producer stops there.
            val ready = Channel<Audio?>(capacity = NEURAL_LOOKAHEAD)
            val producer = launch {
                try {
                    for (piece in pieces) {
                        val audio = if (piece.first && !covered(chunks[piece.offset])) null else synthesize(piece.text)
                        ready.send(audio)
                        if (audio == null) break
                    }
                    ready.close()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    // Delivered after the pieces already made, at the piece that failed.
                    ready.close(error)
                }
            }
            try {
                for (piece in pieces) {
                    index = firstIndex + piece.offset
                    val audio = ready.receive()
                    currentCoroutineContext().ensureActive()
                    if (audio == null) {
                        uncovered = index
                        break
                    }
                    if (piece.first) onStart(index)
                    play(audio)
                    if (piece.last) onChunkDone(index)
                }
            } finally {
                producer.cancel()
            }
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        onFailure(index, error)
        return
    } catch (error: LinkageError) {
        onFailure(index, error)
        return
    }
    uncovered?.let {
        onUncovered(it)
        return
    }
    onDone()
}

/**
 * After chunk [uncoveredOffset] is handed to the phone voice, the next request starts at the following chunk and
 * plays its first sentence first (see [playNeuralChunks]). Returns that chunk and the exact text its first piece
 * will synthesize, so the worker can prepare it while the phone voice speaks; null at the end of the chapter.
 */
internal fun nextNeuralPrefetch(chunks: List<String>, uncoveredOffset: Int): Pair<String, String>? {
    val chunk = chunks.getOrNull(uncoveredOffset + 1) ?: return null
    return chunk to (splitNeuralPiece(chunk)?.first ?: chunk)
}
