package eu.kanade.tachiyomi.ui.reader.viewer.text.shared

sealed class TtsHandoffState<out P> {

    object Idle : TtsHandoffState<Nothing>()
    data class PreFetching(val anchorChapterId: Long?) : TtsHandoffState<Nothing>()
    data class Cached<out P>(val payload: P) : TtsHandoffState<P>()

    val isIdle: Boolean get() = this is Idle
    val isPreFetching: Boolean get() = this is PreFetching
    val cachedOrNull: P? get() = (this as? Cached<P>)?.payload
}

/**
 * The state once the prefetch that set [own] has finished with [payload] (null when it failed). Listening may have
 * stopped, or started again elsewhere, while it ran: its chapter would then follow the wrong one, so it is dropped.
 */
fun <P> TtsHandoffState<P>.afterPrefetch(own: TtsHandoffState.PreFetching, payload: P?): TtsHandoffState<P> = when {
    this !== own -> this
    payload == null -> TtsHandoffState.Idle
    else -> TtsHandoffState.Cached(payload)
}
