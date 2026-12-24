package eu.kanade.tachiyomi.tsuzuki.anime.player

import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import kotlin.math.roundToLong

internal fun AnimePlayerModel.skipCurrentSegment() {
    val segment = state.value.activeAniSkip ?: return
    skippedSegments.add(segment)
    seekTo(segment.end)
}

internal fun AnimePlayerModel.resetAniSkip() {
    aniSkipJob?.cancel()
    aniSkipJob = null
    aniSkipAttempt = null
    mutableState.update { it.copy(aniSkipSegments = emptyList()).withMergedChapters() }
}

internal fun AnimePlayerModel.loadAniSkip() {
    val current = state.value
    val episode = current.episode ?: return
    if (!TsuzukiAnime.enabled || current.loading || current.failed || current.duration < 1.0 ||
        current.settings.aniSkipMode == AniSkipMode.OFF
    ) {
        return
    }
    val attempt = episode.id to current.duration.roundToLong()
    if (!shouldRequestAniSkip(
            current.settings.aniSkipMode,
            current.settings.aniSkipIgnoreWithChapters,
            current.fileChapters,
            current.timestamps,
        )
    ) {
        if (aniSkipGateLogged != attempt) {
            aniSkipGateLogged = attempt
            AnimeLog.i(
                "AniSkip not requested: the video has ${current.fileChapters.size} chapter(s) and " +
                    "${current.timestamps.size} source timestamp(s)",
            )
        }
        if (aniSkipAttempt != null || current.aniSkipSegments.isNotEmpty()) resetAniSkip()
        return
    }
    if (aniSkipAttempt == attempt) return
    AnimeLog.i("AniSkip lookup for episode ${episode.id}")
    resetAniSkip()
    aniSkipAttempt = attempt
    aniSkipJob = viewModelScope.launch {
        try {
            val segments = aniSkip.segments(episode, current.duration)
            if (aniSkipAttempt == attempt) {
                mutableState.update { it.copy(aniSkipSegments = segments).withMergedChapters() }
                autoSkipIfReady()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logcat(LogPriority.WARN, error) { "AniSkip interval lookup failed" }
        }
    }
}

internal fun AnimePlayerModel.autoSkipIfReady() {
    val current = state.value
    val segment = current.activeAniSkip ?: return
    if (current.settings.aniSkipMode == AniSkipMode.AUTO && current.playing &&
        segment.canAutoSkip(current.position, current.settings.aniSkipIntroDelay) &&
        skippedSegments.add(segment)
    ) {
        seekTo(segment.end)
    }
}
