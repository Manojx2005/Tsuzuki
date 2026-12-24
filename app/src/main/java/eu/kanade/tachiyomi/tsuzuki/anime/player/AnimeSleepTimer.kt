package eu.kanade.tachiyomi.tsuzuki.anime.player

/** The sleep timer: pause at a time, or when the episode ends. Times are `SystemClock.elapsedRealtime()`. */
internal sealed interface AnimeSleepTimer {
    data class At(val deadline: Long) : AnimeSleepTimer
    data object EndOfEpisode : AnimeSleepTimer
}

/** The durations offered, in minutes. */
internal val animeSleepMinutes = listOf(15, 30, 45, 60, 90)

internal fun animeSleepAfter(minutes: Int, now: Long): AnimeSleepTimer.At =
    AnimeSleepTimer.At(now + minutes * 60_000L)

/** Whole seconds until the timer runs out (rounded up, never negative); null when it waits for the episode's end. */
internal fun AnimeSleepTimer.secondsLeft(now: Long): Int? = when (this) {
    is AnimeSleepTimer.At -> ((deadline - now).coerceAtLeast(0) + 999).div(1000).toInt()
    AnimeSleepTimer.EndOfEpisode -> null
}

/** Whether the end of an episode is where to stop: always for that choice, and when the time just ran out. */
internal fun AnimeSleepTimer?.stopsAtEpisodeEnd(now: Long): Boolean = when (this) {
    null -> false
    AnimeSleepTimer.EndOfEpisode -> true
    is AnimeSleepTimer.At -> now >= deadline
}
