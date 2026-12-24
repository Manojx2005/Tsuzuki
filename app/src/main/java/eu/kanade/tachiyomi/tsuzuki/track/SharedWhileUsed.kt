package eu.kanade.tachiyomi.tsuzuki.track

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn

private const val KEEP_MS = 5_000L

/**
 * One upstream for every screen that listens. The tracker sign-in state watches two settings per tracker; a separate
 * copy for each open page made closing a book cancel all of them in the first frame of Back (about 14 ms on the S22).
 * After the last listener leaves, the old value is forgotten, so the next one never sees a stale sign-in.
 */
internal fun <T> Flow<T>.sharedWhileUsed(scope: CoroutineScope): Flow<T> =
    shareIn(scope, SharingStarted.WhileSubscribed(KEEP_MS, replayExpirationMillis = 0), replay = 1)
