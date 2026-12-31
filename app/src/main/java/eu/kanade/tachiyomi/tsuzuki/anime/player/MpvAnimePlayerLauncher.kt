package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.describeAnimeVideo
import eu.kanade.tachiyomi.tsuzuki.anime.formatMpvLog
import eu.kanade.tachiyomi.tsuzuki.anime.mpvLogPriority
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimePlayback
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimePlayerBackend
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimePlayerLauncher
import eu.kanade.tsuzuki.animeplayer.MpvPlayer
import `is`.xyz.mpv.MPVLib
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File

internal object MpvAnimePlayerLauncher : AnimePlayerLauncher {
    override fun launch(context: Context, request: AnimePlayback.Request): Boolean {
        if (!MpvPlayer.isAvailable) return false
        AnimePlayback.startActivity(context, request)
        return true
    }

    override fun createBackend(): AnimePlayerBackend? = if (MpvPlayer.isAvailable) MpvAnimePlayerBackend() else null
}

private class MpvAnimePlayerBackend : AnimePlayerBackend, AnimePlayerExtras {
    private var created = false
    private var previewCache: File? = null
    private var defaultUserAgent: String? = null

    /** mpv's volume without ducking: read when ducking starts, changed by [setVolumeBoost]. */
    private var volume = 100.0
    private var ducked = false
    private var secondSubtitleSet = false
    private var statisticsPage = 0
    private var surfaceSize = 0 to 0
    private var appliedSettings: AnimePlayerSettings? = null
    private var externalTracks: Pair<List<Track>, List<Track>>? = null
    private var eventObserver: MPVLib.EventObserver? = null
    private var logObserver: MPVLib.LogObserver? = null
    private var loadStartedAt = 0L
    private var listener: AnimePlayerBackend.Listener? = null
    private var contentResolver: android.content.ContentResolver? = null

    /** A6.8: descriptors of local anime files mpv is reading (fd://N); closed on the next load and on close. */
    private val openDescriptors = mutableListOf<ParcelFileDescriptor>()

    /** A6.8: an issued local content:// file as fd://N (mpv cannot open content://); anything else unchanged. */
    private fun playableAddress(url: String): String? {
        if (!eu.kanade.tachiyomi.tsuzuki.anime.local.LocalAnimeVideos.isIssued(url)) return url
        val descriptor = try {
            contentResolver?.openFileDescriptor(android.net.Uri.parse(url), "r")
        } catch (e: Exception) {
            AnimeLog.w("could not open a local anime file", e)
            null
        } ?: return null
        openDescriptors += descriptor
        return "fd://${descriptor.fd}"
    }

    private fun closeDescriptors() {
        openDescriptors.forEach { runCatching { it.close() } }
        openDescriptors.clear()
    }

    /** Same order as BaseMPVView.initialize(): create, options, init, then post-init options and observers. */
    override fun initialize(context: Context, listener: AnimePlayerBackend.Listener) {
        previewCache = context.cacheDir
        contentResolver = context.applicationContext.contentResolver
        val configDir = File(context.filesDir, "mpv").apply { mkdirs() }
        // Aniyomi copies cacert.pem from assets into the mpv config dir and points tls-ca-file at it.
        val caFile = File(configDir, "cacert.pem")
        context.assets.open("cacert.pem").use { input ->
            if (!caFile.exists() || caFile.length() != input.available().toLong()) {
                caFile.outputStream().use { input.copyTo(it) }
            }
        }
        File(configDir, "mpv.conf").apply { if (!exists()) createNewFile() }
        val fontsDir = AnimeSubtitleFonts.install(context, configDir)

        this.listener = listener
        val events = newEventObserver(listener)
        eventObserver = events
        MpvPlayer.addObserver(events)
        // mpv's own diagnostics (failed opens, TLS and HTTP errors) were invisible before: route them to logcat.
        val logs = MPVLib.LogObserver { prefix, level, text ->
            mpvLogPriority(level, BuildConfig.DEBUG)?.let { priority ->
                Log.println(priority, AnimeLog.TAG, formatMpvLog(prefix, text))
            }
        }
        logObserver = logs
        MpvPlayer.addLogObserver(logs)

        MpvPlayer.create(context, "v")
        created = true
        setOpt("config", "yes")
        setOpt("config-dir", configDir.path)
        for (opt in arrayOf("gpu-shader-cache-dir", "icc-cache-dir")) setOpt(opt, context.cacheDir.path)
        setOpt("vo", "gpu")
        setOpt("profile", "fast")
        setOpt("hwdec", "auto")
        setOpt("msg-level", "all=v")
        setOpt("ytdl", "no")
        setOpt("tls-verify", "yes")
        setOpt("tls-ca-file", caFile.path)
        AnimeSubtitleFonts.options(fontsDir).forEach { (name, value) -> setOpt(name, value) }
        setOpt("demuxer-max-bytes", "${64 * 1024 * 1024}")
        setOpt("demuxer-max-back-bytes", "${64 * 1024 * 1024}")
        setOpt("input-default-bindings", "yes")
        setOpt("keep-open", "yes")
        setOpt("idle", "yes")
        MpvPlayer.init()

        // Post-init (BaseMPVView): force-window would crash before the surface is attached.
        setOpt("force-window", "no")
        defaultUserAgent = MPVLib.getPropertyString("user-agent")

        MpvPlayer.observeProperty("time-pos", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MpvPlayer.observeProperty("duration", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MpvPlayer.observeProperty("demuxer-cache-time", MPVLib.mpvFormat.MPV_FORMAT_DOUBLE)
        MpvPlayer.observeProperty("eof-reached", MPVLib.mpvFormat.MPV_FORMAT_FLAG)
        MpvPlayer.observeProperty("paused-for-cache", MPVLib.mpvFormat.MPV_FORMAT_FLAG)
        MpvPlayer.observeProperty("seeking", MPVLib.mpvFormat.MPV_FORMAT_FLAG)
        MpvPlayer.observeProperty("track-list/count", MPVLib.mpvFormat.MPV_FORMAT_INT64)
        MpvPlayer.observeProperty("sid", MPVLib.mpvFormat.MPV_FORMAT_STRING)
        MpvPlayer.observeProperty("aid", MPVLib.mpvFormat.MPV_FORMAT_STRING)
        MpvPlayer.observeProperty("secondary-sid", MPVLib.mpvFormat.MPV_FORMAT_STRING)
    }

    private fun setOpt(name: String, value: String) {
        if (!MpvPlayer.optionOrFalse(name, value)) AnimeLog.w("mpv rejected option $name=$value")
    }

    private val trackProperties = setOf("sid", "aid", "secondary-sid")

    private var pausedForCache = false

    /**
     * Owner 2026-11-28: resuming stuck for a few frames and started late. A precise (hr) seek to `start` decodes and
     * drops every frame from the keyframe before it; a resume does not need that. The first seek of a resumed file
     * goes to the keyframe, and precise seeking comes back once playback has restarted.
     */
    private var keyframeStart = false
    private var seeking = false

    private fun reportBuffering(listener: AnimePlayerBackend.Listener) = listener.onBuffering(pausedForCache || seeking)

    override fun setMediaTitle(title: String) {
        MpvPlayer.property("force-media-title", title)
    }

    private fun newEventObserver(listener: AnimePlayerBackend.Listener) = object : MPVLib.EventObserver {
        override fun eventProperty(property: String) {
            if (property in trackProperties) listener.onTracksChanged()
        }

        override fun eventProperty(property: String, value: Long) {
            if (property == "track-list/count") listener.onTracksChanged()
        }

        override fun eventProperty(property: String, value: String) {
            if (property in trackProperties) listener.onTracksChanged()
        }

        override fun eventProperty(property: String, value: Boolean) {
            when (property) {
                "eof-reached" -> if (value) listener.onEnded()
                "paused-for-cache" -> {
                    pausedForCache = value
                    reportBuffering(listener)
                }
                "seeking" -> {
                    seeking = value
                    reportBuffering(listener)
                }
            }
        }

        override fun eventProperty(property: String, value: Double) {
            when (property) {
                "duration" -> listener.onDuration(value)
                "time-pos" -> listener.onPosition(value)
                "demuxer-cache-time" -> listener.onBuffered(value)
            }
        }

        override fun event(eventId: Int) {
            when (eventId) {
                MPVLib.mpvEventId.MPV_EVENT_SEEK -> listener.onSeek()
                MPVLib.mpvEventId.MPV_EVENT_START_FILE -> AnimeLog.i("mpv START_FILE (${sinceLoad()})")
                MPVLib.mpvEventId.MPV_EVENT_END_FILE -> AnimeLog.i("mpv END_FILE (${sinceLoad()})")
                MPVLib.mpvEventId.MPV_EVENT_PLAYBACK_RESTART -> if (keyframeStart) {
                    keyframeStart = false
                    MpvPlayer.property("hr-seek", "default")
                    AnimeLog.i("mpv resumed at a keyframe (${sinceLoad()})")
                }
                MPVLib.mpvEventId.MPV_EVENT_FILE_LOADED -> {
                    AnimeLog.i("mpv FILE_LOADED (${sinceLoad()})")
                    listener.onLoaded()
                }
            }
        }

        override fun efEvent(err: String?) {
            if (err.isNullOrBlank()) {
                AnimeLog.w("mpv end-file reported an error with no detail (${sinceLoad()})")
                return
            }
            AnimeLog.e("mpv end-file error: $err (${sinceLoad()})")
            listener.onError(err)
        }
    }

    private fun sinceLoad() = "+${SystemClock.elapsedRealtime() - loadStartedAt} ms since loadfile"

    override fun load(video: Video, resumePosition: Double, subtitles: List<Track>) {
        externalTracks = subtitles to video.audioTracks
        loadStartedAt = SystemClock.elapsedRealtime()
        AnimeLog.i("mpv loadfile start=${"%.1f".format(resumePosition)}s ${describeAnimeVideo(video)}")
        val command = try {
            animeMpvLoadCommand(video, resumePosition)
        } catch (e: AnimeUnsupportedVideoUrlException) {
            AnimeLog.w("refused to load video: ${e.message}")
            listener?.onError(e.message)
            return
        }
        closeDescriptors()
        // A second subtitle belongs to the file it was chosen in; the model chooses again once this one is loaded.
        if (secondSubtitleSet) selectSecondSubtitle(null)
        // A6.8: the validated address is swapped for the descriptor only after the URL check passed.
        command[1] = playableAddress(video.videoUrl) ?: run {
            listener?.onError("The local video file could not be opened")
            return
        }
        keyframeStart = resumePosition.isFinite() && resumePosition > 0
        MpvPlayer.property("hr-seek", if (keyframeStart) "no" else "default")
        val headers = video.headers
        MpvPlayer.property("referrer", headers?.get("Referer").orEmpty())
        MpvPlayer.property("user-agent", headers?.get("User-Agent") ?: defaultUserAgent.orEmpty())
        MpvPlayer.command("change-list", "http-header-fields", "clr", "")
        headers?.forEach { (name, value) ->
            if (!name.equals("Referer", ignoreCase = true) && !name.equals("User-Agent", ignoreCase = true)) {
                MpvPlayer.command("change-list", "http-header-fields", "append", "$name: $value")
            }
        }
        // Sources can require demuxer options (e.g. force_mpegts for image-prefixed HLS segments).
        // Pass them to this file only, including the validated resume position.
        MpvPlayer.command(*command)
    }

    override fun attach(surface: Surface) {
        MpvPlayer.attachSurface(surface)
        MpvPlayer.property("vo", "gpu")
        setOpt("force-window", "yes")
    }

    override fun resize(width: Int, height: Int) {
        AnimeLog.i("surfaceChanged ${width}x$height")
        MpvPlayer.property("android-surface-size", "${width}x$height")
        surfaceSize = width to height
        if (appliedSettings?.aspect == AnimeVideoAspect.STRETCH) applyAspect(AnimeVideoAspect.STRETCH)
    }

    override fun detach() {
        AnimeLog.i("surfaceDestroyed: detaching surface")
        MpvPlayer.property("vo", "null")
        setOpt("force-window", "no")
        MpvPlayer.detachSurface()
    }

    override fun seekTo(seconds: Double) {
        MpvPlayer.command("seek", seconds.toString(), "absolute+exact")
    }

    override fun setPaused(paused: Boolean) {
        MPVLib.setPropertyBoolean("pause", paused)
    }

    override fun setDucked(ducked: Boolean) {
        if (ducked == this.ducked) return
        if (ducked) volume = MPVLib.getPropertyDouble("volume") ?: return
        this.ducked = ducked
        applyVolume()
    }

    override fun setVolumeBoost(percent: Int) {
        volume = 100.0 + percent.coerceIn(animeVolumeBoostCaps)
        applyVolume()
    }

    private fun applyVolume() {
        MPVLib.setPropertyDouble("volume", if (ducked) volume * 0.25 else volume)
    }

    // Adapted from Aniyomi (Apache-2.0): app/src/main/java/eu/kanade/tachiyomi/ui/player/PlayerViewModel.kt
    private fun applyAspect(aspect: AnimeVideoAspect) {
        val (width, height) = surfaceSize
        MPVLib.setPropertyDouble("video-aspect-override", animeAspectOverride(aspect, width, height))
    }

    override fun applySettings(settings: AnimePlayerSettings) {
        val previous = appliedSettings
        if (settings.speed != previous?.speed) MPVLib.setPropertyDouble("speed", settings.speed.toDouble())
        if (settings.subtitleScale != previous?.subtitleScale) {
            MPVLib.setPropertyDouble("sub-scale", settings.subtitleScale.toDouble())
        }
        if (settings.subtitleDelay != previous?.subtitleDelay) {
            MPVLib.setPropertyDouble("sub-delay", settings.subtitleDelay.toDouble())
        }
        if (settings.secondSubtitleDelay != (previous ?: AnimePlayerSettings()).secondSubtitleDelay) {
            MpvPlayer.property("secondary-sub-delay", settings.secondSubtitleDelay.toString())
        }
        if (settings.subtitleSpeed != (previous ?: AnimePlayerSettings()).subtitleSpeed) {
            MpvPlayer.property("sub-speed", settings.subtitleSpeed.toString())
        }
        // mpv logs a rejected value itself (e.g. sub-border-style on an older libmpv).
        changedSubtitleStyleOptions(previous?.subtitleStyle, settings.subtitleStyle).forEach { (name, value) ->
            MpvPlayer.property(name, value)
        }
        if (settings.hwdec != previous?.hwdec) MpvPlayer.property("hwdec", settings.hwdec)
        changedAnimeMpvOptions(previous, settings).forEach { (name, value) -> MpvPlayer.property(name, value) }
        if (settings.aspect != (previous ?: AnimePlayerSettings()).aspect) applyAspect(settings.aspect)
        appliedSettings = settings
    }

    override fun tracks(): List<AnimePlayerTrack> {
        externalTracks?.let { (subtitles, audio) ->
            externalTracks = null
            subtitles.forEach { track ->
                val address = playableAddress(track.url) ?: return@forEach
                MpvPlayer.command("sub-add", *externalTrackArgs(address, track.lang))
            }
            audio.forEach { track ->
                // AY7: a saved episode's audio is a bare absolute path in its own folder, like its video.
                val address = track.url.toHttpUrlOrNull()?.toString() ?: track.url.takeIf { it.startsWith("/") }
                address?.let { MpvPlayer.command("audio-add", *externalTrackArgs(it, track.lang)) }
                    ?: AnimeLog.w("skipped an audio track that is not an http(s) address")
            }
        }
        val count = MPVLib.getPropertyInt("track-list/count") ?: 0
        return (0 until count).mapNotNull { index ->
            val path = "track-list/$index"
            val type = MPVLib.getPropertyString("$path/type")
            val kind = AnimeTrackKind.entries.firstOrNull { it.mpvType == type } ?: return@mapNotNull null
            val id = MPVLib.getPropertyInt("$path/id") ?: return@mapNotNull null
            val selected = MPVLib.getPropertyBoolean("$path/selected") == true
            // mpv marks both subtitles as selected; main-selection is 0 for the main one and 1 for the second.
            val secondary = kind == AnimeTrackKind.SUBTITLE && selected &&
                MPVLib.getPropertyInt("$path/main-selection") == 1
            AnimePlayerTrack(
                id = id,
                kind = kind,
                language = MPVLib.getPropertyString("$path/lang"),
                title = MPVLib.getPropertyString("$path/title"),
                codec = MPVLib.getPropertyString("$path/codec"),
                selected = selected && !secondary,
                forced = MPVLib.getPropertyBoolean("$path/forced") == true,
                secondary = secondary,
            )
        }
    }

    override fun chapters(): List<AnimeFileChapter> {
        val count = MPVLib.getPropertyInt("chapter-list/count") ?: 0
        return (0 until count).mapNotNull { index ->
            val start = MPVLib.getPropertyDouble("chapter-list/$index/time") ?: return@mapNotNull null
            // mpv reports an untitled chapter as "(unnamed)"; the seek bar shows no name for it.
            val title = MPVLib.getPropertyString("chapter-list/$index/title")?.takeUnless { it == "(unnamed)" }
            AnimeFileChapter(title, start)
        }
    }

    override fun selectTrack(kind: AnimeTrackKind, id: Int?) {
        val property = if (kind == AnimeTrackKind.SUBTITLE) "sid" else "aid"
        // mpv refuses a track that is already shown as the other subtitle.
        if (kind == AnimeTrackKind.SUBTITLE && id != null && secondSubtitleSet &&
            MPVLib.getPropertyString("secondary-sid") == id.toString()
        ) {
            selectSecondSubtitle(null)
        }
        MpvPlayer.property(property, id?.toString() ?: "no")
    }

    override fun selectSecondSubtitle(id: Int?) {
        secondSubtitleSet = id != null
        MpvPlayer.property("secondary-sid", id?.toString() ?: "no")
    }

    override fun addTrackFile(kind: AnimeTrackKind, file: ParcelFileDescriptor, name: String): Int? {
        try {
            val before = trackIds(kind)
            val command = if (kind == AnimeTrackKind.SUBTITLE) "sub-add" else "audio-add"
            MpvPlayer.command(command, "fd://${file.fd}", "auto", name, animeAddedTrackLanguage(name).orEmpty())
            val trackId = (trackIds(kind) - before).maxOrNull() ?: return null
            openDescriptors += file
            return trackId
        } finally {
            if (file !in openDescriptors) runCatching { file.close() }
        }
    }

    private fun trackIds(kind: AnimeTrackKind): Set<Int> {
        val count = MPVLib.getPropertyInt("track-list/count") ?: 0
        return (0 until count).mapNotNullTo(mutableSetOf()) { index ->
            MPVLib.getPropertyInt("track-list/$index/id")
                ?.takeIf { MPVLib.getPropertyString("track-list/$index/type") == kind.mpvType }
        }
    }

    // Adapted from Aniyomi (Apache-2.0):
    // app/src/main/java/eu/kanade/tachiyomi/ui/player/controls/components/sheets/MoreSheet.kt
    override fun showStatistics(page: Int) {
        if (page == statisticsPage) return
        if ((page == 0) != (statisticsPage == 0)) {
            MpvPlayer.command("script-binding", "stats/display-stats-toggle")
        }
        if (page != 0) MpvPlayer.command("script-binding", "stats/display-page-$page")
        statisticsPage = page
    }

    override fun isPortraitVideo(): Boolean? {
        val width = MPVLib.getPropertyInt("video-params/w")?.takeIf { it > 0 } ?: return null
        val height = MPVLib.getPropertyInt("video-params/h")?.takeIf { it > 0 } ?: return null
        val turned = (MPVLib.getPropertyInt("video-params/rotate") ?: 0) % 180 != 0
        return if (turned) width > height else height > width
    }

    override fun capturePreview(): File? {
        if (!created) return null
        val target = File(previewCache ?: return null, "anime-preview-${java.util.UUID.randomUUID()}.png")
        // libmpv's async command prefix moves screenshot encoding/writing off the caller thread.
        // Request while the video is still attached; the frame store waits for a complete PNG on IO.
        MpvPlayer.command("async", "screenshot-to-file", target.path, "video")
        return target
    }

    override fun captureScreenshot(target: File): Boolean {
        if (!created) return false
        val subtitles = appliedSettings?.screenshotSubtitles == true
        MpvPlayer.command("async", "screenshot-to-file", target.path, if (subtitles) "subtitles" else "video")
        return true
    }

    override fun close() {
        eventObserver?.let(MpvPlayer::removeObserver)
        eventObserver = null
        logObserver?.let(MpvPlayer::removeLogObserver)
        logObserver = null
        closeDescriptors()
        if (created) {
            created = false
            MpvPlayer.destroy()
        }
    }
}
