package eu.kanade.tachiyomi.tsuzuki.anime

/** How much of an episode counts as watched, unless the player settings say otherwise. */
internal const val ANIME_SEEN_FRACTION = 0.85

internal data class AnimePlaybackCheckpoint(
    val position: Double,
    val duration: Double,
    val watchSeconds: Long,
    /** The viewer's "Mark an episode watched at", for [animeEpisodeSeen]. */
    val seenFraction: Double = ANIME_SEEN_FRACTION,
)

internal fun animeEpisodeSeen(
    position: Double,
    duration: Double,
    fraction: Double = ANIME_SEEN_FRACTION,
): Boolean = position.isFinite() && duration.isFinite() && duration > 0 && position >= duration * fraction

/** Counts playback increments while excluding jumps from seeking or restoring a position. */
internal class AnimePlaybackProgress {
    private var position: Double? = null
    private var duration = 0.0
    private var watchSeconds = 0.0
    private var changed = false
    private var skipIncrement = true

    @Synchronized
    fun onPosition(seconds: Double, playbackRate: Float = 1f) {
        if (!seconds.isFinite() || seconds < 0.0) return
        val last = position
        if (last != null && !skipIncrement) {
            val elapsed = (seconds - last) / playbackRate
            if (elapsed in 0.0..2.0) watchSeconds += elapsed
        }
        skipIncrement = false
        if (last != null && last != seconds) changed = true
        position = seconds
    }

    @Synchronized
    fun onDuration(seconds: Double) {
        if (seconds.isFinite() && seconds > 0.0) duration = seconds
    }

    @Synchronized
    fun skipNextIncrement() {
        skipIncrement = true
    }

    @Synchronized
    fun resumePosition(): Double? = position

    @Synchronized
    fun checkpoint(): AnimePlaybackCheckpoint? {
        val seconds = position ?: return null
        if (!changed) return null
        changed = false
        val wholeSeconds = watchSeconds.toLong()
        watchSeconds -= wholeSeconds
        return AnimePlaybackCheckpoint(seconds, duration, wholeSeconds)
    }
}
