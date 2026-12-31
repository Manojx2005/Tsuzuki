package eu.kanade.presentation.tsuzuki.components

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.plus

/**
 * What a screen showed last, kept while the tabs exist (N31). A tab is thrown away when another one opens, and one that
 * starts from an empty list draws blank frames and loses its scroll position each time it comes back. The value stays
 * here, but nothing is read from the database once nobody has looked for [KEEP_READING_MS].
 */
internal class WarmFlows(scope: CoroutineScope?) : ViewModel() {
    // For viewModel(), which needs a constructor without parameters.
    constructor() : this(null)

    private val sharingScope = scope ?: (viewModelScope + Dispatchers.Default)
    private val flows = HashMap<String, StateFlow<Any?>>()

    /** The shared [flow] for [key]; null until its first value. Only call this on the main thread. */
    @Suppress("UNCHECKED_CAST") // A key always belongs to one flow.
    fun <T : Any> get(key: String, flow: () -> Flow<T>): StateFlow<T?> = flows.getOrPut(key) {
        flow().stateIn(sharingScope, SharingStarted.WhileSubscribed(KEEP_READING_MS), null)
    } as StateFlow<T?>

    companion object {
        const val KEEP_READING_MS = 5_000L
    }
}

/** One for the whole activity: the tab that reads ahead is not the tab that shows it. */
@Composable
internal fun rememberWarmFlows(): WarmFlows {
    val owner = LocalActivity.current as? ViewModelStoreOwner ?: checkNotNull(LocalViewModelStoreOwner.current)
    return viewModel<WarmFlows>(owner)
}

/** The last value of [flow], also on the first frame after coming back; null only before the first one ever. */
@Composable
internal fun <T : Any> rememberWarm(key: String, flow: () -> Flow<T>): T? {
    val warm = rememberWarmFlows()
    val value by remember(warm, key) { warm.get(key, flow) }.collectAsState()
    return value
}

/** Reads [flow] once, after this screen has settled, so the screen that needs it opens with its content. */
@Composable
internal fun <T : Any> PrewarmFlow(flow: StateFlow<T?>) {
    LaunchedEffect(flow) {
        delay(PREWARM_DELAY_MS)
        flow.filterNotNull().first()
    }
}

internal const val PREWARM_DELAY_MS = 600L
