package eu.kanade.tachiyomi.tsuzuki.tts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred

/**
 * [size] interchangeable slots (Kokoro engines). A free slot goes to the waiter with the highest priority, oldest
 * first, so the sentence the listener is about to hear never queues behind chapters being prepared ahead.
 */
internal class PriorityPool(val size: Int) {
    private class Waiter(val priority: Int, val order: Long, val slot: CompletableDeferred<Int>)

    private val lock = Any()
    private val free = ArrayDeque((0 until size).toList())
    private val waiters = mutableListOf<Waiter>()
    private var order = 0L

    init {
        require(size >= 1)
    }

    suspend fun <R> use(priority: Int, block: suspend (slot: Int) -> R): R {
        val slot = acquire(priority)
        try {
            return block(slot)
        } finally {
            release(slot)
        }
    }

    private suspend fun acquire(priority: Int): Int {
        val waiter = synchronized(lock) {
            free.removeFirstOrNull()?.let { return it }
            Waiter(priority, order++, CompletableDeferred()).also { waiters += it }
        }
        try {
            return waiter.slot.await()
        } catch (error: CancellationException) {
            synchronized(lock) {
                // Granted between the cancellation and this block: hand the slot on.
                if (!waiters.remove(waiter)) releaseLocked(waiter.slot.getCompleted())
            }
            throw error
        }
    }

    private fun release(slot: Int) = synchronized(lock) { releaseLocked(slot) }

    private fun releaseLocked(slot: Int) {
        val next = waiters.minWithOrNull(compareBy<Waiter>({ -it.priority }, { it.order }))
        if (next == null) {
            free.addLast(slot)
        } else {
            waiters.remove(next)
            next.slot.complete(slot)
        }
    }

    companion object {
        const val LISTENING = 2
        const val PREPARING = 0
    }
}
