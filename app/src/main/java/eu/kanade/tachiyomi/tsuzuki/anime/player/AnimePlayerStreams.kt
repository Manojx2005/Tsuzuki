package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeNoPlayableVideoException
import eu.kanade.tachiyomi.tsuzuki.anime.AnimePlaybackProgress
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeStreamException
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeStreamResolver
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.describeAnimeVideo
import eu.kanade.tachiyomi.tsuzuki.anime.excludedAnimeGroups
import eu.kanade.tachiyomi.tsuzuki.anime.filterAnimeGroups
import eu.kanade.tachiyomi.tsuzuki.anime.toSourceEpisode
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeCustomCover
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.model.editedAnimeTitle
import tachiyomi.domain.items.episode.model.Episode
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

internal fun AnimePlayerModel.setQuality(resolution: Int) {
    if (candidates.isEmpty() || (resolution == quality.get() && resolution == state.value.resolution)) return
    quality.set(resolution)
    saveProgress()
    streams = AnimeStreamQueue(candidates, resolution, loader = hosterLoader)
    tryNextStream()
}

/**
 * AY1: load a hoster the user picked in the quality sheet (a lazy one, or a retry of a failed one) and play
 * its videos, in the source's order: an explicit choice of server is not overridden by another hoster.
 */
internal fun AnimePlayerModel.loadHoster(index: Int) {
    val loader = hosterLoader ?: return
    val entry = loader.states.value.getOrNull(index) ?: return
    if (entry.state == AnimeHosterState.Loading || hosterChoiceJob?.isActive == true) return
    hosterChoiceJob = viewModelScope.launch {
        val stateJob = launch { loader.states.collect { list -> mutableState.update { it.copy(hosters = list) } } }
        try {
            withContext(Dispatchers.IO) { loader.loadHoster(index) }
        } finally {
            stateJob.cancel()
        }
        val picked = (loader.states.value[index].state as? AnimeHosterState.Ready)?.videos.orEmpty()
        mutableState.update { it.copy(hosters = loader.states.value) }
        if (picked.isEmpty()) return@launch
        candidates = loader.videos()
        val qualities = candidates.mapNotNull(Video::animeResolution).distinct().sortedDescending()
        mutableState.update { it.copy(qualities = qualities) }
        playHosterVideos(picked)
    }
}

internal fun AnimePlayerModel.selectHosterVideo(hosterIndex: Int, videoIndex: Int) {
    val entry = hosterLoader?.states?.value?.getOrNull(hosterIndex) ?: return
    val videos = (entry.state as? AnimeHosterState.Ready)?.videos ?: return
    val selected = videos.getOrNull(videoIndex) ?: return
    playHosterVideos(videos, selected)
}

private fun AnimePlayerModel.playHosterVideos(videos: List<Video>, selected: Video? = null) {
    saveProgress()
    streams = AnimeStreamQueue(videos, 0, selected?.let { it to it })
    tryNextStream()
}

internal fun AnimePlayerModel.openEpisode(id: Long, restoredPosition: Double? = null) {
    val pickedVideo = selectedVideo
    selectedVideo = null
    capturePreview()
    closeSeekPictures()
    targetEpisodeId = id
    resetAniSkip()
    skippedSegments.clear()
    saveProgress()
    cancelCountdown()
    cancelledCountdown = false
    loadingJob?.cancel()
    hosterChoiceJob?.cancel()
    hosterJob?.cancel()
    hosterJob = null
    fileWatchdog?.cancel()
    episodeGroupsJob?.cancel()
    waitingForFile = false
    cancelPendingLoad()
    addTracksJob?.cancel()
    addedTracks.clear()
    streams = null
    candidates = emptyList()
    hosterLoader = null
    source = null
    lastFailure = null
    tracker = AnimePlaybackProgress()
    mutableState.update { current ->
        AnimePlayerState(
            title = current.title,
            sourceId = current.sourceId,
            coverUrl = current.coverUrl,
            autoplay = current.autoplay,
            settings = current.settings,
            fallbackNotice = current.fallbackNotice,
            holdingSpeed = current.holdingSpeed,
            volumeBoost = current.volumeBoost,
            sleepTimer = current.sleepTimer,
            sleepSecondsLeft = current.sleepSecondsLeft,
            statisticsPage = current.statisticsPage,
        )
    }
    syncPause()
    val openedAt = SystemClock.elapsedRealtime()
    loadingJob = viewModelScope.launch {
        try {
            val episode = checkNotNull(library.getEpisode(id))
            val anime = checkNotNull(library.getAnime(episode.animeId))
            val episodes = library.getEpisodes(anime.id)
            val restored = restoredPosition?.takeIf { it.isFinite() && it >= 0 }
            val start = animeResumeStart(
                saved = restored ?: episode.lastSecondSeen.toDouble(),
                seen = restored == null && episode.seen,
                knownDuration = episode.totalSeconds.toDouble(),
                restored = restored != null,
                keepSeen = state.value.settings.keepWatchedPosition,
            )
            keepRestoredStart = restored != null
            mutableState.update {
                it.copy(
                    title = anime.memo.editedAnimeTitle(anime.title),
                    sourceId = anime.source,
                    coverUrl = AnimeCustomCover.url(
                        context,
                        anime.id,
                        AnimeCustomCover.preference(anime.id).get(),
                    ) ?: anime.thumbnailUrl,
                    episode = episode,
                    position = start,
                )
            }
            updateEpisodeQueue(episodes, id, anime.memo.excludedAnimeGroups())
            episodeGroupsJob = viewModelScope.launch {
                library.observeExcludedGroups(anime.id)
                    .catch { error -> logcat(LogPriority.WARN, error) { "Could not observe anime episode groups" } }
                    .collect { groups -> updateEpisodeQueue(episodes, id, groups) }
            }
            val offline = if (pickedVideo == null) {
                downloads.offlineVideo(anime.source, anime.id, episode.id, offlinePlaybackOwner)
            } else {
                null
            }
            if (offline != null) {
                queueVideo(offline)
                return@launch
            }
            AnimeLog.i("open episode ${episode.id}: source=${anime.source} start=${"%.1f".format(start)}s")
            val (entry, loader) = withContext(Dispatchers.IO) {
                val sources = Injekt.get<AnimeSourceManager>()
                sources.ensureLoaded()
                AnimeLog.i("extensions loaded (+${SystemClock.elapsedRealtime() - openedAt} ms)")
                val entry = checkNotNull(sources.get(anime.source)) { "Source not installed: ${anime.source}" }
                AnimeLog.i("requesting videos from ${entry.extensionName} (lib ${entry.libVersion})")
                // AY1: every non-lazy hoster at once; a dead or hanging one doesn't fail the episode.
                val hosters = withTimeoutOrNull(ANIME_HOSTER_TIMEOUT_MS) {
                    AnimeStreamResolver.hosters(entry.source, entry.libVersion, episode.toSourceEpisode())
                } ?: throw AnimeStreamException("The source did not respond within 20 s")
                entry to AnimeHosterLoader(hosters, { AnimeStreamResolver.hosterVideos(entry.source, it) })
            }
            val selectedQuality = quality.get()
            // ANIME-FAST-START: the hosters load in a job of their own, so the ones still loading when
            // playback starts keep going (quality sheet, fallback) until the episode changes or closes.
            val hosters = Job(viewModelScope.coroutineContext[Job])
            hosterJob = hosters
            loader.start(CoroutineScope(viewModelScope.coroutineContext + hosters + Dispatchers.IO))
            val first = pickedVideo?.let { it to it } ?: withContext(Dispatchers.IO) {
                val resolvePreferred: (suspend (Video) -> Video?)? = if (selectedQuality <= 0) {
                    { candidate ->
                        try {
                            resolveStream(entry, candidate)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            AnimeLog.w("could not resolve preferred video ${describeAnimeVideo(candidate)}", e)
                            null
                        }
                    }
                } else {
                    null
                }
                loader.awaitPlayable(selectedQuality, resolvePreferred)
            }
            hosterLoader = loader
            val videos = loader.videos()
            val answered = loader.states.value.filterNot { it.hoster.lazy }
            AnimeLog.i(
                "source returned ${videos.size} video(s) from " +
                    "${answered.count { it.state is AnimeHosterState.Ready }}/${answered.size} hoster(s)" +
                    "${if (loader.settled()) "" else ", the rest still loading"} " +
                    "(+${SystemClock.elapsedRealtime() - openedAt} ms)",
            )
            videos.forEach { AnimeLog.d("candidate ${describeAnimeVideo(it)}") }
            source = entry
            candidates = videos
            if (videos.isEmpty()) {
                // Every hoster failed: show the first real cause, not a generic "no video".
                lastFailure = hosterLoader?.states?.value
                    ?.firstNotNullOfOrNull { (it.state as? AnimeHosterState.Error)?.cause }
            }
            val qualities = candidates.mapNotNull(Video::animeResolution).distinct().sortedDescending()
            mutableState.update { it.copy(qualities = qualities, hosters = hosterLoader?.states?.value.orEmpty()) }
            streams = AnimeStreamQueue(candidates, selectedQuality, first, loader)
            tryNextStream()
            if (!loader.settled()) followLateHosters(loader, hosters, openedAt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnimeLog.e("Could not open anime episode", e)
            fail(e)
        }
    }
}

/** ANIME-FAST-START: hosters that answer after playback started reach the quality sheet and [candidates]. */
private fun AnimePlayerModel.followLateHosters(loader: AnimeHosterLoader, hosters: Job, openedAt: Long) {
    val scope = CoroutineScope(viewModelScope.coroutineContext + hosters)
    scope.launch {
        loader.states.collect { list ->
            if (hosterLoader !== loader) return@collect
            candidates = loader.videos()
            val qualities = candidates.mapNotNull(Video::animeResolution).distinct().sortedDescending()
            mutableState.update { it.copy(hosters = list, qualities = qualities) }
        }
    }
    scope.launch {
        loader.awaitSettled()
        AnimeLog.i(
            "all hosters answered: ${loader.videos().size} video(s) " +
                "(+${SystemClock.elapsedRealtime() - openedAt} ms)",
        )
    }
}

private fun AnimePlayerModel.updateEpisodeQueue(episodes: List<Episode>, episodeId: Long, excludedGroups: Set<String>) {
    if (targetEpisodeId != episodeId) return
    val (previous, next) = adjacentAnimeEpisodes(episodes.filterAnimeGroups(excludedGroups, episodeId), episodeId)
    mutableState.update {
        it.copy(episodes = episodes.filterAnimeGroups(excludedGroups), previous = previous, next = next)
    }
    if (next == null) cancelCountdown()
}

private suspend fun AnimePlayerModel.resolveStream(entry: RegisteredAnimeSource, candidate: Video): Video {
    val video = withTimeoutOrNull(ANIME_HOSTER_TIMEOUT_MS) {
        AnimeStreamResolver.resolve(entry.source, entry.libVersion, candidate)
    } ?: throw AnimeStreamException("The source did not resolve the stream within 20 s")
    return withLocalServer(entry, AnimeStreamResolver.withSourceHeaders(entry.source, video))
        .also { AnimeLog.i("resolved video ${describeAnimeVideo(it)}") }
}

/**
 * Aniyomi comparison (2026-11-28): extensions (lib 17) can hand out `http://localhost:1/...` placeholders and
 * serve the stream from a local server they create (`createHttpServer`); Aniyomi starts it and rewrites the
 * addresses to its port before `loadfile` (`Video.copyHttpServer`). Without it those videos could not play.
 */
private fun AnimePlayerModel.withLocalServer(entry: RegisteredAnimeSource, video: Video): Video {
    if (!video.usesHttpServer()) return video
    val http = entry.source as? eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
        ?: throw AnimeStreamException("The source needs a local server it does not provide")
    stopLocalServer()
    val server = checkNotNull(http.createHttpServer()) { "The source did not create its local server" }
    server.start()
    if (!server.isRunning()) throw AnimeStreamException("The source's local server did not start")
    localServer = server
    AnimeLog.i("local server for ${entry.extensionName} on port ${server.listeningPort}")
    return video.copyHttpServer(server.listeningPort)
}

internal fun AnimePlayerModel.stopLocalServer() {
    localServer?.let { runCatching { it.stop() } }
    localServer = null
}

internal fun AnimePlayerModel.tryNextStream(fallback: Boolean = false) {
    val entry = source ?: return fail(lastFailure)
    val queue = streams ?: return fail(lastFailure)
    closeSeekPictures()
    fileWatchdog?.cancel()
    waitingForFile = false
    cancelPendingLoad()
    tracker.skipNextIncrement()
    mutableState.update {
        it.copy(
            loading = true,
            revealed = false,
            failed = false,
            ended = false,
            tracks = emptyList(),
            fileChapters = emptyList(),
            timestamps = emptyList(),
            aniSkipSegments = emptyList(),
            chapters = emptyList(),
            bufferedUntil = it.position,
            fallbackNotice = it.fallbackNotice + if (fallback) 1 else 0,
        )
    }
    syncPause()
    // When called after obtaining the source, that job is about to return. Other calls replace
    // any pending resolution from an earlier quality choice.
    val oldJob = loadingJob
    loadingJob = viewModelScope.launch {
        val video = withContext(Dispatchers.IO) {
            queue.next { candidate ->
                try {
                    resolveStream(entry, candidate)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AnimeLog.w("could not resolve video ${describeAnimeVideo(candidate)}", e)
                    lastFailure = e
                    throw e
                }
            }
        }
        if (video == null) {
            AnimeLog.e("no playable video left (fallback=$fallback)")
            fail(lastFailure ?: AnimeNoPlayableVideoException())
        } else {
            queueVideo(video)
        }
    }
    oldJob?.cancel()
}

internal fun AnimePlayerModel.queueVideo(video: Video) {
    cancelPendingLoad()
    if (!externalUnavailable && !forceInternal) {
        val launch = animeExternalLaunch(
            choice = AnimeExternalChoice.from(externalPlayer.get()),
            url = video.videoUrl,
            title = animeMediaTitle(state.value.title, state.value.episode?.name),
            positionSeconds = state.value.position,
            headers = video.headers?.toMap().orEmpty(),
            subtitles = video.subtitleTracks.map { AnimeExternalLaunch.Subtitle(it.url, it.lang) },
        )
        if (launch != null) {
            currentVideo = video
            AnimeLog.i("external player ${launch.packageName ?: "chooser"} for ${describeAnimeVideo(video)}")
            mutableState.update { it.copy(external = launch) }
            return
        }
    }
    videoPreparation = viewModelScope.launch {
        val subtitles = prepareAnimeSubtitleTracks(video.subtitleTracks) { File(context.cacheDir, "anime-subs") }
        pendingLoad = AnimePlayerModel.PendingLoad(video, subtitles)
        loadPending()
    }
}

internal fun AnimePlayerModel.cancelPendingLoad() {
    videoPreparation?.cancel()
    videoPreparation = null
    pendingLoad = null
}

internal fun AnimePlayerModel.loadPending() {
    if (!attached) return
    val (video, subtitles) = pendingLoad ?: return
    pendingLoad = null
    waitingForFile = true
    currentVideo = video
    loadedStart = state.value.position
    resumeChecked = loadedStart <= 0 || keepRestoredStart
    keepRestoredStart = false
    restartPending = false
    resetAniSkip()
    addTracksJob?.cancel()
    addedTracks.forEach { it.id = null }
    mutableState.update {
        it.copy(
            resolution = video.animeResolution,
            buffering = false,
            fileChapters = emptyList(),
            timestamps = video.timestamps,
        ).withMergedChapters()
    }
    backend.setMediaTitle(animeMediaTitle(state.value.title, state.value.episode?.name))
    backend.load(video, state.value.position, subtitles)
    // AY1: mpv can stall without FILE_LOADED or an error; treat silence as a failed stream.
    fileWatchdog?.cancel()
    fileWatchdog = viewModelScope.launch {
        delay(ANIME_FILE_LOADED_WATCHDOG_MS)
        if (waitingForFile && currentVideo === video) {
            AnimeLog.w("mpv FILE_LOADED watchdog: nothing after ${ANIME_FILE_LOADED_WATCHDOG_MS / 1000} s")
            val failure = AnimeStreamException("The stream did not start within 30 s")
            lastFailure = failure
            if (streams == null) fail(failure) else tryNextStream(fallback = true)
        }
    }
}
