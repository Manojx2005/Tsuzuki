package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.AnimePlaybackCheckpoint
import eu.kanade.tachiyomi.tsuzuki.anime.AnimePlaybackProgress
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTrackProgressJob
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimePlayback
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimePlayerBackend
import eu.kanade.tachiyomi.tsuzuki.widget.refreshWatchingWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.model.editedAnimeTitle
import tachiyomi.domain.items.episode.model.Episode
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

internal class AnimePlayerModel(
    internal val context: Context,
    internal val request: AnimePlayback.Request,
    internal val backend: AnimePlayerBackend,
    internal val library: AnimeLibraryStore,
    internal val downloads: AnimeDownloads,
    preferences: PreferenceStore,
    internal val aniSkip: AniSkipLookup,
    internal val processScope: CoroutineScope,
    restoredPosition: Double?,
    restoredPaused: Boolean,
) : ViewModel() {
    internal val previewGate = eu.kanade.tachiyomi.tsuzuki.anime.preview.PreviewCaptureGate()
    internal val frames by lazy { Injekt.get<eu.kanade.tachiyomi.tsuzuki.anime.preview.AnimeFrameStore>() }
    internal val basePreferences by lazy { Injekt.get<eu.kanade.domain.base.BasePreferences>() }
    internal val playerPreferences = AnimePlayerPreferences(preferences)
    internal val quality = playerPreferences.quality
    private val autoplay = playerPreferences.autoplay
    internal val externalPlayer = playerPreferences.externalPlayer
    internal val forceInternal = (request as? AnimePlayback.Request.Episode)?.forceInternal == true
    internal var selectedVideo = (request as? AnimePlayback.Request.Episode)?.selectedVideo
    private val downloadAhead = eu.kanade.tachiyomi.tsuzuki.anime.animeDownloadAhead(preferences)
    private val markDuplicatesSeen = eu.kanade.tachiyomi.tsuzuki.anime.animeMarkDuplicatesSeen(preferences)

    /** The episode whose download-ahead check already ran (once per episode, past 35 %). */
    private var downloadAheadChecked: Long? = null

    /** A6.5: set once no app could open the video, so Tsuzuki plays this episode itself. */
    internal var externalUnavailable = false
    internal val mutableState = MutableStateFlow(
        AnimePlayerState(autoplay = autoplay.get(), settings = playerPreferences.get()),
    )
    val state = mutableState.asStateFlow()

    private val writes = Channel<PlaybackWrite>(Channel.UNLIMITED)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build(),
        )
        .setOnAudioFocusChangeListener(::onFocusChanged, Handler(Looper.getMainLooper()))
        .build()

    internal var foreground = false
    private var focusRegistered = false
    private var focused = false
    internal var attached = false
    internal var initialized = false
    private var wantsPlayback = !restoredPaused
    internal var waitingForFile = false
    internal var tracker = AnimePlaybackProgress()
    internal val offlinePlaybackOwner = Any()
    internal var loadingJob: Job? = null
    internal var episodeGroupsJob: Job? = null
    private var countdownJob: Job? = null
    internal var cancelledCountdown = false
    internal data class PendingLoad(val video: Video, val subtitles: List<Track>)

    internal var pendingLoad: PendingLoad? = null
    internal var videoPreparation: Job? = null
    internal var streams: AnimeStreamQueue? = null
    internal var hosterLoader: AnimeHosterLoader? = null
    internal var hosterChoiceJob: Job? = null

    /** ANIME-FAST-START: the hosters still loading after playback started; cancelled with the episode. */
    internal var hosterJob: Job? = null
    internal var fileWatchdog: Job? = null
    internal var source: RegisteredAnimeSource? = null
    internal var candidates = emptyList<Video>()
    internal val directTrackOverrides = mutableMapOf<AnimeTrackKind, String>()
    internal var lastFailure: Throwable? = null
    internal var currentVideo: Video? = null
    internal var loadedStart = 0.0
    internal var resumeChecked = true

    /** AY4: the first load after process death keeps its restored position even near the end. */
    internal var keepRestoredStart = false
    internal var restartPending = false

    internal val extras = backend as? AnimePlayerExtras

    /**
     * Subtitle and audio files the viewer added to this episode. mpv drops them with every new stream, so they are
     * added again after each load; [id] is null in between.
     */
    internal class AddedTrack(val kind: AnimeTrackKind, val file: Uri, val name: String) {
        var id: Int? = null
        var selected = true
    }

    internal val addedTracks = mutableListOf<AddedTrack>()
    internal var addTracksJob: Job? = null

    /** The second subtitle of a video that belongs to no show (nothing to save it under). */
    internal var directSecondSubtitle = ""
    private var sleepJob: Job? = null
    internal var aniSkipJob: Job? = null
    internal var aniSkipAttempt: Pair<Long, Long>? = null
    internal var aniSkipGateLogged: Pair<Long, Long>? = null
    internal val skippedSegments = mutableSetOf<AniSkipSegment>()

    private val currentSeekPictures = MutableStateFlow<AnimeSeekBitmaps?>(null)

    /** P3.7: the playing video's pictures for the seek bar; not in [state], which changes for every second played. */
    val seekPictures = currentSeekPictures.asStateFlow()
    private var seekPicturesVideo: Video? = null
    private var seekPicturesJob: Job? = null

    val shouldResume: Boolean get() = wantsPlayback
    var targetEpisodeId: Long? = (request as? AnimePlayback.Request.Episode)?.id
        internal set

    init {
        processScope.launch {
            for (write in writes) {
                try {
                    when (write) {
                        is PlaybackWrite.Progress -> library.saveProgress(write.episodeId, write.checkpoint)
                            ?.let { seen ->
                                AnimeTrackProgressJob.enqueue(context, seen)
                                markDuplicatesOf(seen)
                            }
                        PlaybackWrite.RefreshWidget -> refreshWatchingWidget(context)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logcat(LogPriority.WARN, e) { "Could not apply anime playback update" }
                }
            }
        }
        viewModelScope.launch { repeatAnimeCheckpoints(::saveProgress) }
        try {
            writeMpvConf()
            backend.initialize(context, playerEvents())
            initialized = true
            backend.applySettings(state.value.settings)
            when (request) {
                is AnimePlayback.Request.Direct -> {
                    mutableState.update { it.copy(title = request.video.videoTitle) }
                    queueVideo(request.video)
                }
                is AnimePlayback.Request.Episode -> openEpisode(request.id, restoredPosition)
            }
        } catch (e: Exception) {
            AnimeLog.e("Could not initialize anime playback", e)
            fail(e)
        }
    }

    /** The viewer's mpv.conf lines, read by mpv as it starts. Untouched until they have saved some. */
    private fun writeMpvConf() {
        if (!playerPreferences.mpvConf.isSet()) return
        try {
            File(File(context.filesDir, "mpv").apply { mkdirs() }, "mpv.conf")
                .writeText(playerPreferences.mpvConf.get().trimEnd() + "\n")
        } catch (e: java.io.IOException) {
            AnimeLog.w("could not write mpv.conf", e)
        }
    }

    fun attach(surface: Surface) {
        if (!initialized) return
        backend.attach(surface)
        attached = true
        loadPending()
        syncPause()
    }

    fun resize(width: Int, height: Int) {
        if (attached) backend.resize(width, height)
    }

    fun detach(closing: Boolean = false) {
        if (!attached) return
        // Surface destruction can precede onStop/onCleared. Request while the native video output still exists.
        capturePreview(closing = closing)
        attached = false
        syncPause()
        backend.detach()
    }

    fun setForeground(visible: Boolean) {
        foreground = visible
        if (visible) {
            requestFocus()
            if (state.value.ended) startCountdown()
        } else {
            cancelCountdown()
            abandonFocus()
            saveProgress()
            writes.trySend(PlaybackWrite.RefreshWidget)
        }
        syncPause()
    }

    fun togglePlayback() = setPlaying(state.value.ended || !state.value.playing)

    fun setPlaying(play: Boolean, retainAudioFocus: Boolean = false) {
        if (state.value.failed) return
        if (play && state.value.ended) restartAfterEnd()
        wantsPlayback = play
        if (play) {
            requestFocus()
        } else if (!retainAudioFocus) {
            abandonFocus()
        }
        syncPause()
    }

    private fun restartAfterEnd() {
        when (animePlayAfterEnd(state.value.duration)) {
            AnimePlayAfterEnd.SEEK_TO_START -> seekTo(0.0)
            AnimePlayAfterEnd.RELOAD -> {
                val video = currentVideo ?: return
                AnimeLog.i("play after end with unknown duration: loading the stream again from 0")
                cancelCountdown()
                tracker.skipNextIncrement()
                mutableState.update {
                    it.copy(position = 0.0, bufferedUntil = 0.0, ended = false, loading = true, revealed = false)
                }
                queueVideo(video)
            }
        }
    }

    fun seekBy(seconds: Int) = seekTo(state.value.position + seconds)

    fun seekTo(seconds: Double) {
        val current = state.value
        if (current.duration <= 0 || current.loading || current.failed || !seconds.isFinite()) return
        val position = seconds.coerceIn(0.0, current.duration)
        cancelCountdown()
        tracker.skipNextIncrement()
        tracker.onPosition(position)
        tracker.skipNextIncrement()
        backend.seekTo(position)
        mutableState.update { it.copy(position = position, ended = false) }
        syncPause()
    }

    fun previous() {
        state.value.previous?.let { navigateTo(it.id) }
    }

    fun next() {
        state.value.next?.let { navigateTo(it.id) }
    }

    fun selectEpisode(id: Long) {
        if (id != targetEpisodeId && state.value.episodes.any { it.id == id }) navigateTo(id)
    }

    fun setSettings(settings: AnimePlayerSettings) {
        playerPreferences.set(settings)
        val updated = playerPreferences.get()
        if (updated.speed != state.value.settings.speed) tracker.skipNextIncrement()
        mutableState.update { it.copy(settings = updated) }
        applySettings()
        if (state.value.volumeBoost > updated.volumeBoostCap) setVolumeBoost(updated.volumeBoostCap)
        if (updated.aniSkipMode == AniSkipMode.OFF) {
            resetAniSkip()
        } else {
            loadAniSkip()
            autoSkipIfReady()
        }
    }

    private fun applySettings() {
        val current = state.value
        if (initialized) backend.applySettings(current.settings.copy(speed = current.playbackSpeed))
    }

    /** Held on the picture: faster until let go. Never saved, and it ends by itself whenever playback stops. */
    fun holdSpeed(hold: Boolean) {
        val current = state.value
        if (current.holdingSpeed == hold || (hold && !current.playing)) return
        tracker.skipNextIncrement()
        mutableState.update { it.copy(holdingSpeed = hold) }
        applySettings()
    }

    /** Loudness past full system volume, up to the viewer's limit. */
    fun setVolumeBoost(percent: Int) {
        val boost = percent.coerceIn(0, state.value.settings.volumeBoostCap)
        if (!initialized || extras == null || boost == state.value.volumeBoost) return
        extras.setVolumeBoost(boost)
        mutableState.update { it.copy(volumeBoost = boost) }
    }

    fun showStatistics(page: Int) {
        if (!initialized || extras == null || page !in 0..ANIME_STATISTICS_PAGES) return
        extras.showStatistics(page)
        mutableState.update { it.copy(statisticsPage = page) }
    }

    /** Lives in the model, so it goes on through episode changes and rotation. */
    fun setSleepTimer(timer: AnimeSleepTimer?) {
        sleepJob?.cancel()
        sleepJob = null
        val left = timer?.secondsLeft(SystemClock.elapsedRealtime())
        mutableState.update { it.copy(sleepTimer = timer, sleepSecondsLeft = left) }
        if (timer == null || left == null) return
        sleepJob = viewModelScope.launch {
            while (true) {
                val seconds = timer.secondsLeft(SystemClock.elapsedRealtime()) ?: return@launch
                mutableState.update { it.copy(sleepSecondsLeft = seconds) }
                if (seconds <= 0) break
                delay(1_000)
            }
            sleepNow()
        }
    }

    /** The timer ran out: pause, also when the next episode is loading or counting down. */
    internal fun sleepNow() {
        AnimeLog.i("sleep timer ended")
        val job = sleepJob
        mutableState.update { it.copy(sleepTimer = null, sleepSecondsLeft = null) }
        // Coming back to a finished episode must not start the countdown again either.
        dismissCountdown()
        wantsPlayback = false
        abandonFocus()
        syncPause()
        notice(R.string.tsz_anime_player_sleep_done)
        sleepJob = null
        job?.cancel()
    }

    private val noticeResults = MutableSharedFlow<Int>(extraBufferCapacity = 4)

    /** Short messages for the player's snackbar, as string resources. */
    val notices = noticeResults.asSharedFlow()

    internal fun notice(@StringRes message: Int) {
        noticeResults.tryEmit(message)
    }

    /** A subtitle or audio file the viewer picked: added to the playing video and shown at once. */
    fun addTrackFile(kind: AnimeTrackKind, file: Uri, name: String) {
        if (extras == null) return
        addedTracks.filter { it.kind == kind }.forEach { it.selected = false }
        addedTracks += AddedTrack(kind, file, name)
        addPickedTracks()
    }

    fun setAutoplay(enabled: Boolean) {
        autoplay.set(enabled)
        mutableState.update { it.copy(autoplay = enabled) }
        cancelledCountdown = !enabled
        if (enabled) startCountdown() else cancelCountdown()
    }

    fun dismissCountdown() {
        cancelledCountdown = true
        cancelCountdown()
    }

    fun retry() {
        if (!initialized) return
        val episode = state.value.episode?.id ?: (request as? AnimePlayback.Request.Episode)?.id
        if (episode != null) {
            val current = state.value
            openEpisode(episode, current.position.takeUnless { animeStartIsAtEnd(it, current.duration) } ?: 0.0)
        } else if (request is AnimePlayback.Request.Direct) {
            mutableState.update { it.copy(loading = true, failed = false, revealed = false) }
            queueVideo(request.video)
        }
    }

    private fun navigateTo(id: Long) {
        wantsPlayback = true
        requestFocus()
        openEpisode(id)
    }

    /** Aniyomi parity: other unseen episodes with the same number become seen too (when the setting is on). */
    private suspend fun markDuplicatesOf(seen: Episode) {
        if (!markDuplicatesSeen.get()) return
        val duplicates = eu.kanade.tachiyomi.tsuzuki.anime.animeDuplicateEpisodes(
            library.getEpisodes(seen.animeId),
            seen,
        )
        if (duplicates.isNotEmpty()) library.setEpisodesSeen(duplicates, true)
    }

    /** Aniyomi parity: past 35 % of a saved episode whose next one is saved too, queue the next N unseen ones. */
    internal fun checkDownloadAhead(seconds: Double) {
        val current = state.value
        val episode = current.episode ?: return
        val amount = downloadAhead.get()
        if (amount <= 0 || downloadAheadChecked == episode.id || current.duration <= 0) return
        if (seconds < current.duration * eu.kanade.tachiyomi.tsuzuki.anime.ANIME_DOWNLOAD_AHEAD_FRACTION) return
        downloadAheadChecked = episode.id
        val ordered = current.episodes.sortedWith(eu.kanade.tachiyomi.tsuzuki.anime.animeEpisodeNumberOrder)
        processScope.launch(Dispatchers.IO) {
            try {
                val queue = downloads.state.value
                val saved = queue.entries.filter {
                    it.status ==
                        eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus.Saved
                }
                    .mapTo(hashSetOf()) { it.episodeId }
                val ahead = eu.kanade.tachiyomi.tsuzuki.anime.animeEpisodesToDownloadAhead(
                    ordered,
                    episode.id,
                    saved,
                    queue.entries.mapTo(hashSetOf()) { it.episodeId },
                    amount,
                )
                if (ahead.isEmpty()) return@launch
                val anime = library.getAnime(episode.animeId) ?: return@launch
                val sourceName = Injekt.get<AnimeSourceManager>().get(anime.source)?.source?.name.orEmpty()
                AnimeLog.i("download ahead: ${ahead.size} episode(s) of anime ${anime.id}")
                downloads.enqueue(anime.source, sourceName, anime.memo.editedAnimeTitle(anime.title), ahead)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AnimeLog.w("could not queue episodes ahead", e)
            }
        }
    }

    /** The extension's local HTTP server for the playing video, if it needs one (closed on the next one). */
    @Volatile internal var localServer: eu.kanade.tachiyomi.animesource.model.HttpServer? = null

    internal fun fail(error: Throwable? = null) {
        cancelPendingLoad()
        waitingForFile = false
        mutableState.update { it.copy(loading = false, failed = true, error = error) }
        syncPause()
    }

    internal fun startCountdown() {
        val current = state.value
        if (!foreground || !current.ended || !current.autoplay || current.next == null ||
            cancelledCountdown || countdownJob?.isActive == true
        ) {
            return
        }
        // A stream that broke off counts as ended too, but the rest of the episode was never shown.
        if (current.duration > 0 && animeEndPosition(current.position, current.duration) < current.duration) return
        countdownJob = viewModelScope.launch {
            for (seconds in 5 downTo 1) {
                mutableState.update { it.copy(nextIn = seconds) }
                delay(1000)
            }
            if (state.value.sleepTimer.stopsAtEpisodeEnd(SystemClock.elapsedRealtime())) sleepNow() else next()
        }
    }

    internal fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        mutableState.update { it.copy(nextIn = null) }
    }

    private fun requestFocus() {
        if (!initialized || !foreground || !wantsPlayback || focusRegistered) return
        focused = audio?.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        focusRegistered = focused
    }

    private fun abandonFocus() {
        if (focusRegistered) audio?.abandonAudioFocusRequest(focusRequest)
        focusRegistered = false
        focused = false
        if (initialized) backend.setDucked(false)
    }

    private fun onFocusChanged(change: Int) {
        if (!foreground || !initialized) return
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                focused = true
                backend.setDucked(false)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> backend.setDucked(true)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> focused = false
            AudioManager.AUDIOFOCUS_LOSS -> {
                wantsPlayback = false
                abandonFocus()
            }
        }
        syncPause()
    }

    internal var revealFrom = 0.0
    internal var revealTimeout: Job? = null

    internal fun reveal() {
        revealTimeout?.cancel()
        if (!state.value.revealed) mutableState.update { it.copy(revealed = true) }
        readVideoShape()
        openSeekPictures()
    }

    /**
     * P3.7: asks the source once per video, and only after the video is on screen so the start never waits for it.
     * Saved episodes and videos opened directly have no source to ask.
     */
    private fun openSeekPictures() {
        val video = currentVideo ?: return
        val http = source?.source as? AnimeHttpSource ?: return
        if (seekPicturesVideo === video || state.value.loading || state.value.failed) return
        closeSeekPictures()
        val pictures = animeSeekPictures(http, video)
        seekPicturesVideo = video
        currentSeekPictures.value = pictures
        seekPicturesJob = viewModelScope.launch(Dispatchers.IO) { pictures.run() }
    }

    internal fun closeSeekPictures() {
        seekPicturesJob?.cancel()
        seekPicturesJob = null
        seekPicturesVideo = null
        currentSeekPictures.value = null
    }

    /** Only the "Follow the video" orientation needs it; mpv knows it from the first frame on. */
    internal fun readVideoShape() {
        val current = state.value
        if (current.portraitVideo != null || current.settings.orientation != AnimePlayerOrientation.VIDEO) return
        val portrait = extras?.isPortraitVideo() ?: return
        mutableState.update { it.copy(portraitVideo = portrait) }
    }

    internal fun syncPause() {
        val current = state.value
        val playing = foreground && attached && focused && wantsPlayback &&
            !current.loading && !current.ended && !current.failed
        if (current.playing && !playing) capturePreview()
        if (current.playing != playing) tracker.skipNextIncrement()
        if (initialized) backend.setPaused(!playing)
        mutableState.update { it.copy(playing = playing) }
        if (!playing) holdSpeed(false)
        // A paused or finished video has nothing to wait for: show the frame it stopped on.
        if (!playing && !current.loading && !current.revealed) reveal()
    }

    internal val screenshotResults = kotlinx.coroutines.flow.MutableSharedFlow<AnimeScreenshotResult>(
        extraBufferCapacity = 1,
    )

    /** A6.7: one event per Screenshot tap (snackbar "Saved to Pictures/Tsuzuki" + Share, or the failure line). */
    val screenshots = screenshotResults as kotlinx.coroutines.flow.SharedFlow<AnimeScreenshotResult>

    /** A6.5: the other app returned; save where it stopped (it may report nothing). */
    fun onExternalResult(result: AnimeExternalResult?) {
        val start = state.value.external?.positionMs
        mutableState.update { it.copy(external = null) }
        AnimeLog.i("external player returned ${result ?: "no position"}")
        if (result == null || (request as? AnimePlayback.Request.Episode)?.track != true) return
        // After process death the result comes in before the episode is loaded again; its id is known by then.
        val episodeId = state.value.episode?.id ?: targetEpisodeId ?: return
        writes.trySend(PlaybackWrite.Progress(episodeId, result.checkpoint(start).withSeenSetting()))
        writes.trySend(PlaybackWrite.RefreshWidget)
    }

    /** A6.5: no app could open the video; play it here instead. */
    fun onExternalUnavailable() {
        externalUnavailable = true
        mutableState.update { it.copy(external = null) }
        currentVideo?.let(this::queueVideo)
    }

    internal fun saveProgress() {
        if ((request as? AnimePlayback.Request.Episode)?.track != true) return
        val episodeId = state.value.episode?.id ?: return
        val checkpoint = tracker.checkpoint() ?: return
        writes.trySend(PlaybackWrite.Progress(episodeId, checkpoint.withSeenSetting()))
    }

    private fun AnimePlaybackCheckpoint.withSeenSetting() =
        copy(seenFraction = state.value.settings.watchedPercent / 100.0)

    private sealed interface PlaybackWrite {
        data class Progress(val episodeId: Long, val checkpoint: AnimePlaybackCheckpoint) : PlaybackWrite
        data object RefreshWidget : PlaybackWrite
    }

    override fun onCleared() {
        capturePreview(closing = true)
        cancelPendingLoad()
        saveProgress()
        writes.close()
        abandonFocus()
        backend.close()
        stopLocalServer()
        downloads.releaseOfflinePlayback(offlinePlaybackOwner)
    }
}
