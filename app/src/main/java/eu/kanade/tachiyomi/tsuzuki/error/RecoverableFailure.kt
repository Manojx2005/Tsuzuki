package eu.kanade.tachiyomi.tsuzuki.error

import kotlinx.coroutines.CancellationException

/** Retains a caller's fallback for failures while letting coroutine cancellation propagate. */
internal inline fun <T> Result<T>.onRecoverableFailure(report: (Throwable) -> Unit): Result<T> = onFailure { error ->
    if (error is CancellationException) throw error
    report(error)
}
