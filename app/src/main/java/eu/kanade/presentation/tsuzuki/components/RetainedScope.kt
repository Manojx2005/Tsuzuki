package eu.kanade.presentation.tsuzuki.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.retain.RetainedEffect
import androidx.compose.runtime.retain.retain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Like `rememberCoroutineScope`, but turning the phone doesn't stop the work: it ends when the screen or dialog
 * is left. What the work writes to has to be kept with `retain` too, or the new screen won't see it.
 */
@Composable
internal fun rememberRetainedScope(): CoroutineScope {
    val scope = retain { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    RetainedEffect(scope) { onRetire { scope.cancel() } }
    return scope
}
