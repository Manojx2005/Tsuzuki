package eu.kanade.tachiyomi.tsuzuki.massimport

import java.util.concurrent.ConcurrentHashMap

/**
 * Which worker a batch belongs to. A paused worker takes a moment to stop, and a resume in that moment starts the next
 * one with the same link file. The old worker must then neither delete that file nor plan its own restart, which would
 * replace the new worker.
 */
internal class ImportTurns {

    private val turns = ConcurrentHashMap<String, Int>()

    /** The turn a worker of [batchId] remembers when it starts. */
    fun current(batchId: String): Int = turns[batchId] ?: 0

    /** From now on the batch belongs to a new worker. */
    fun next(batchId: String) {
        turns.merge(batchId, 1, Int::plus)
    }

    /** Whether the batch still belongs to the worker that remembered [turn]. */
    fun isStill(batchId: String, turn: Int): Boolean = current(batchId) == turn
}
