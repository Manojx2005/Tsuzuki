package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeStreamException
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimePlayerBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

internal fun AnimePlayerModel.playerEvents() = object : AnimePlayerBackend.Listener {
    override fun onPosition(seconds: Double) = onMain {
        if (state.value.loading || state.value.ended || !seconds.isFinite() || seconds < 0) return@onMain
        if (restartPending && seconds < state.value.duration - ANIME_RESUME_END_MARGIN_SECONDS) {
            restartPending = false
        }
        if (foreground) tracker.onPosition(seconds, state.value.playbackSpeed)
        checkDownloadAhead(seconds)
        readVideoShape()
        if (!state.value.revealed) {
            // mpv first reports the requested start, then plays from the keyframe before it: measure from the
            // lowest clock value seen, or the cover would stay up for the stretch back to the keyframe.
            if (revealFrom.isNaN() || seconds < revealFrom) revealFrom = seconds
            if (seconds >= revealFrom + REVEAL_CLOCK_MOVED_SECONDS && !state.value.buffering) reveal()
        }
        if (abs(state.value.position - seconds) >= 0.1) {
            mutableState.update { it.copy(position = seconds) }
        }
        autoSkipIfReady()
    }

    override fun onDuration(seconds: Double) = onMain {
        if (!seconds.isFinite() || seconds <= 0 || (!waitingForFile && state.value.loading)) return@onMain
        tracker.onDuration(seconds)
        mutableState.update { it.copy(duration = seconds).withMergedChapters() }
        restartIfStartedAtEnd()
        loadAniSkip()
    }

    override fun onBuffered(seconds: Double) = onMain {
        if (seconds.isFinite() && !state.value.loading) {
            mutableState.update { it.copy(bufferedUntil = seconds) }
        }
    }

    override fun onSeek() = onMain { tracker.skipNextIncrement() }

    override fun onBuffering(buffering: Boolean) = onMain {
        if (state.value.buffering != buffering) mutableState.update { it.copy(buffering = buffering) }
    }

    override fun onLoaded() = onMain {
        if (!waitingForFile) return@onMain
        fileWatchdog?.cancel()
        waitingForFile = false
        val chapters = backend.chapters()
        if (chapters.isNotEmpty()) AnimeLog.i("file has ${chapters.size} chapter(s)")
        mutableState.update { it.copy(loading = false, fileChapters = chapters).withMergedChapters() }
        revealFrom = Double.NaN
        revealTimeout?.cancel()
        revealTimeout = viewModelScope.launch {
            // Only a guard for a clock that never reports; a buffering start keeps its cover.
            delay(REVEAL_TIMEOUT_MS)
            while (state.value.buffering) delay(REVEAL_POLL_MS)
            reveal()
        }
        restartIfStartedAtEnd()
        refreshTracks()
        addPickedTracks()
        syncPause()
        loadAniSkip()
    }

    override fun onTracksChanged() = onMain {
        if (!state.value.loading && !state.value.failed) refreshTracks()
    }

    override fun onEnded() = onMain {
        val current = state.value
        if (current.loading || current.ended || current.failed || restartPending) return@onMain
        if (current.duration > 0) {
            val end = animeEndPosition(current.position, current.duration)
            if (end < current.duration) AnimeLog.w("ended at ${end.toInt()}s of ${current.duration.toInt()}s")
            tracker.onPosition(end, current.playbackSpeed)
        }
        saveProgress()
        mutableState.update { it.copy(ended = true) }
        if (current.sleepTimer.stopsAtEpisodeEnd(SystemClock.elapsedRealtime())) {
            sleepNow()
            return@onMain
        }
        syncPause()
        startCountdown()
    }

    override fun onError(detail: String?) = onMain {
        if (state.value.failed || (!waitingForFile && state.value.loading)) return@onMain
        fileWatchdog?.cancel()
        val failure = AnimeStreamException(detail)
        lastFailure = failure
        if (streams == null) fail(failure) else tryNextStream(fallback = true)
    }
}

/** The duration was unknown when the file was opened: if the start we passed is at its end, start over. */
private fun AnimePlayerModel.restartIfStartedAtEnd() {
    val current = state.value
    if (resumeChecked || current.loading || current.duration <= 0) return
    resumeChecked = true
    if (animeStartIsAtEnd(loadedStart, current.duration)) {
        AnimeLog.w(
            "resume ${loadedStart.toInt()}s is at the end of a ${current.duration.toInt()}s file: restarting",
        )
        restartPending = true
        seekTo(0.0)
    }
}

private fun AnimePlayerModel.onMain(block: () -> Unit) {
    viewModelScope.launch(Dispatchers.Main) { block() }
}

/** About seven frames at 24 fps: the picture is flowing, not just the audio clock (owner 2026-11-28). */
private const val REVEAL_CLOCK_MOVED_SECONDS = 0.3

/** Never keep the video covered longer than this after the file loads. */
private const val REVEAL_TIMEOUT_MS = 3_000L
private const val REVEAL_POLL_MS = 100L
