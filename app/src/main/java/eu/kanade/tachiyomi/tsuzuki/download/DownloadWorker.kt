package eu.kanade.tachiyomi.tsuzuki.download

import eu.kanade.tachiyomi.data.download.model.Download
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.minutes

/**
 * Waits until the saved queue is back in memory, or something else is queued. After Android closed the app it runs
 * the download worker again at once, long before the sources are loaded and the queue is restored.
 */
internal suspend fun waitForQueue(restored: StateFlow<Boolean>, queue: StateFlow<List<Download>>) {
    withTimeoutOrNull(RESTORE_WAIT) {
        combine(restored, queue) { isRestored, downloads -> isRestored || downloads.isNotEmpty() }.first { it }
    }
}

private val RESTORE_WAIT = 2.minutes
