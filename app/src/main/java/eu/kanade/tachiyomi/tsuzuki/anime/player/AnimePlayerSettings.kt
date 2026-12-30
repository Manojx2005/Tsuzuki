package eu.kanade.tachiyomi.tsuzuki.anime.player

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import java.util.Locale

internal enum class AnimeTrackKind(val mpvType: String) {
    SUBTITLE("sub"),
    AUDIO("audio"),
}

internal data class AnimePlayerTrack(
    val id: Int,
    val kind: AnimeTrackKind,
    val language: String?,
    val title: String?,
    val codec: String?,
    val selected: Boolean,
    val forced: Boolean = false,
    /** Shown as the second subtitle (mpv `secondary-sid`); [selected] is only ever the main track. */
    val secondary: Boolean = false,
) {
    val preferenceKey: String
        get() = listOf(
            normalizeAnimeLanguage(language) ?: language.orEmpty().lowercase(Locale.ROOT),
            title.orEmpty(),
            codec.orEmpty(),
        ).joinToString("|")
}

/**
 * Subtitles that drift apart were timed for a video with another frame rate, so these are the ratios between the
 * usual ones (23.976, 24 and 25 per second) instead of even steps, which never quite fit.
 */
internal val animeSubtitleSpeeds: List<Float> = listOf(
    23.976f / 25f,
    24f / 25f,
    23.976f / 24f,
    1f,
    24f / 23.976f,
    25f / 24f,
    25f / 23.976f,
)

internal fun nearestAnimeSubtitleSpeed(speed: Float): Float =
    if (speed.isFinite()) animeSubtitleSpeeds.minBy { kotlin.math.abs(it - speed) } else 1f

/** The next faster or slower of [animeSubtitleSpeeds]; stays at the ends. */
internal fun stepAnimeSubtitleSpeed(speed: Float, steps: Int): Float {
    val index = animeSubtitleSpeeds.indexOf(nearestAnimeSubtitleSpeed(speed)) + steps
    return animeSubtitleSpeeds[index.coerceIn(animeSubtitleSpeeds.indices)]
}

internal data class AnimePlayerSettings(
    val speed: Float = 1f,
    val subtitleScale: Float = 1f,
    val subtitleDelay: Float = 0f,
    val secondSubtitleDelay: Float = 0f,
    /** What subtitle times are multiplied by; one of [animeSubtitleSpeeds]. */
    val subtitleSpeed: Float = 1f,
    val hardwareDecoding: Boolean = true,
    val seekGesture: Boolean = true,
    val brightnessGesture: Boolean = true,
    val volumeGesture: Boolean = true,
    val aniSkipMode: AniSkipMode = AniSkipMode.OFF,
    val aniSkipIntroDelay: Int = 3,
    /** AY5: "Don't use AniSkip when the video has chapters" (on, as in Aniyomi). */
    val aniSkipIgnoreWithChapters: Boolean = true,
    val subtitleStyle: AnimeSubtitleStyle = AnimeSubtitleStyle(),
    /** Which hardware decoder, while [hardwareDecoding] is on; see [AnimePlayerSettings.decoder]. */
    val hardwareDecoder: AnimeHardwareDecoder = AnimeHardwareDecoder.AUTO,
    val audioDelay: Float = 0f,
    val pitchCorrection: Boolean = true,
    val audioChannels: AnimeAudioChannels = AnimeAudioChannels.AUTO_SAFE,
    /** How far past full volume a volume swipe may go, in per cent; 0 keeps the system volume as the limit. */
    val volumeBoostCap: Int = 0,
    val filters: AnimeVideoFilters = AnimeVideoFilters(),
    val debanding: AnimeDebanding = AnimeDebanding.NONE,
    val aspect: AnimeVideoAspect = AnimeVideoAspect.FIT,
    val screenshotSubtitles: Boolean = false,
    val seekStep: Int = ANIME_DEFAULT_SEEK_STEP,
    val introSkip: Int = ANIME_DEFAULT_INTRO_SKIP,
    val holdSpeedGesture: Boolean = false,
    val centreTapGesture: Boolean = false,
    val swipeSeekGesture: Boolean = false,
    /** Volume on the left and brightness on the right. */
    val swapLevelSides: Boolean = false,
    /** Seconds the controls stay up while playing. */
    val controlsTimeout: Int = ANIME_DEFAULT_CONTROLS_TIMEOUT,
    val orientation: AnimePlayerOrientation = AnimePlayerOrientation.LANDSCAPE,
    val rememberBrightness: Boolean = false,
    val rememberVolume: Boolean = false,
    val watchedPercent: Int = ANIME_DEFAULT_WATCHED_PERCENT,
    val keepWatchedPosition: Boolean = false,
)

internal class AnimePlayerPreferences(private val store: PreferenceStore) {
    val episodePreviews = store.getEnum(
        "tsuzuki_anime_episode_previews",
        eu.kanade.tachiyomi.tsuzuki.anime.preview.EpisodePreviewMode.ON,
    )
    val quality = store.getInt("tsuzuki_anime_player_quality", 0)
    val autoplay = store.getBoolean("tsuzuki_anime_player_autoplay", true)

    /** A6.5 "Play with": "" Tsuzuki, "*" choose each time, else a package name; see [AnimeExternalChoice]. */
    val externalPlayer = store.getString("tsuzuki_anime_player_external", "")
    val pictureInPicture = store.getBoolean("tsuzuki_anime_player_picture_in_picture", true)
    val preferredSubtitle = store.getString("tsuzuki_anime_player_subtitle", "")
    val preferredAudio = store.getString("tsuzuki_anime_player_audio", "")
    val audioLanguages = store.getString("tsuzuki_anime_player_audio_languages", "")
    val subtitleLanguages = store.getString("tsuzuki_anime_player_subtitle_languages", "")

    fun languages(kind: AnimeTrackKind) = when (kind) {
        AnimeTrackKind.AUDIO -> audioLanguages
        AnimeTrackKind.SUBTITLE -> subtitleLanguages
    }

    fun trackOverride(animeId: Long, kind: AnimeTrackKind) =
        store.getString("tsuzuki_anime_player_track_${animeId}_${kind.mpvType}", "")

    /** The second subtitle chosen for a show; blank for none. */
    fun secondSubtitle(animeId: Long) = store.getString("tsuzuki_anime_player_track_${animeId}_sub2", "")

    private val speed = store.getFloat("tsuzuki_anime_player_speed", 1f)
    private val subtitleScale = store.getFloat("tsuzuki_anime_player_subtitle_scale", 1f)
    private val subtitleDelay = store.getFloat("tsuzuki_anime_player_subtitle_delay", 0f)
    private val secondSubtitleDelay = store.getFloat("tsuzuki_anime_player_second_subtitle_delay", 0f)
    private val subtitleSpeed = store.getFloat("tsuzuki_anime_player_subtitle_speed", 1f)
    val hardwareDecoding = store.getBoolean("tsuzuki_anime_player_hardware_decode", true)
    val seekGesture = store.getBoolean("tsuzuki_anime_player_seek_gesture", true)
    val brightnessGesture = store.getBoolean("tsuzuki_anime_player_brightness_gesture", true)
    val volumeGesture = store.getBoolean("tsuzuki_anime_player_volume_gesture", true)
    private val aniSkipMode = store.getString("tsuzuki_anime_player_aniskip", AniSkipMode.OFF.name)
    private val aniSkipIntroDelay = store.getInt("tsuzuki_anime_player_aniskip_intro_delay", 3)
    val aniSkipIgnoreWithChapters = store.getBoolean("tsuzuki_anime_player_aniskip_ignore_chapters", true)
    val subtitleStyle = AnimeSubtitleStylePreferences(store)
    private val hardwareDecoder = store.getEnum("tsuzuki_anime_player_hardware_decoder", AnimeHardwareDecoder.AUTO)
    private val audioDelay = store.getFloat("tsuzuki_anime_player_audio_delay", 0f)
    val pitchCorrection = store.getBoolean("tsuzuki_anime_player_pitch_correction", true)
    val audioChannels = store.getEnum("tsuzuki_anime_player_audio_channels", AnimeAudioChannels.AUTO_SAFE)
    private val volumeBoostCap = store.getInt("tsuzuki_anime_player_volume_boost_cap", 0)
    private val filterBrightness = store.getInt("tsuzuki_anime_player_filter_brightness", 0)
    private val filterContrast = store.getInt("tsuzuki_anime_player_filter_contrast", 0)
    private val filterSaturation = store.getInt("tsuzuki_anime_player_filter_saturation", 0)
    private val filterGamma = store.getInt("tsuzuki_anime_player_filter_gamma", 0)
    private val filterHue = store.getInt("tsuzuki_anime_player_filter_hue", 0)
    val debanding = store.getEnum("tsuzuki_anime_player_debanding", AnimeDebanding.NONE)
    val aspect = store.getEnum("tsuzuki_anime_player_aspect", AnimeVideoAspect.FIT)
    val screenshotSubtitles = store.getBoolean("tsuzuki_anime_player_screenshot_subtitles", false)
    val seekStep = store.getInt("tsuzuki_anime_player_seek_step", ANIME_DEFAULT_SEEK_STEP)
    private val introSkip = store.getInt("tsuzuki_anime_player_intro_skip", ANIME_DEFAULT_INTRO_SKIP)
    val holdSpeedGesture = store.getBoolean("tsuzuki_anime_player_hold_speed_gesture", false)
    val centreTapGesture = store.getBoolean("tsuzuki_anime_player_centre_tap_gesture", false)
    val swipeSeekGesture = store.getBoolean("tsuzuki_anime_player_swipe_seek_gesture", false)
    val swapLevelSides = store.getBoolean("tsuzuki_anime_player_swap_level_sides", false)
    private val controlsTimeout = store.getInt("tsuzuki_anime_player_controls_timeout", ANIME_DEFAULT_CONTROLS_TIMEOUT)
    val orientation = store.getEnum("tsuzuki_anime_player_orientation", AnimePlayerOrientation.LANDSCAPE)
    val rememberBrightness = store.getBoolean("tsuzuki_anime_player_remember_brightness", false)
    val rememberVolume = store.getBoolean("tsuzuki_anime_player_remember_volume", false)
    val watchedPercent = store.getInt("tsuzuki_anime_player_watched_percent", ANIME_DEFAULT_WATCHED_PERCENT)
    val keepWatchedPosition = store.getBoolean("tsuzuki_anime_player_keep_watched_position", false)

    /** The last levels (0..1, -1 for none) for the two "remember" switches: this device's own, so not in backups. */
    val lastBrightness = store.getFloat(Preference.appStateKey("tsuzuki_anime_player_brightness_value"), -1f)
    val lastVolume = store.getFloat(Preference.appStateKey("tsuzuki_anime_player_volume_value"), -1f)

    /** Extra lines for mpv.conf; written to the file when a player opens, once the viewer has saved any. */
    val mpvConf = store.getString("tsuzuki_anime_player_mpv_conf", "")

    fun get() = AnimePlayerSettings(
        speed = speed.get().bounded(0.25f, 3f, 1f),
        subtitleScale = subtitleScale.get().bounded(0.5f, 2f, 1f),
        subtitleDelay = subtitleDelay.get().bounded(-10f, 10f, 0f),
        secondSubtitleDelay = secondSubtitleDelay.get().bounded(-10f, 10f, 0f),
        subtitleSpeed = nearestAnimeSubtitleSpeed(subtitleSpeed.get()),
        hardwareDecoding = hardwareDecoding.get(),
        seekGesture = seekGesture.get(),
        brightnessGesture = brightnessGesture.get(),
        volumeGesture = volumeGesture.get(),
        aniSkipMode = AniSkipMode.entries.firstOrNull { it.name == aniSkipMode.get() } ?: AniSkipMode.OFF,
        aniSkipIntroDelay = aniSkipIntroDelay.get().coerceIn(0, 30),
        aniSkipIgnoreWithChapters = aniSkipIgnoreWithChapters.get(),
        subtitleStyle = subtitleStyle.get(),
        hardwareDecoder = hardwareDecoder.get(),
        audioDelay = audioDelay.get().bounded(-10f, 10f, 0f),
        pitchCorrection = pitchCorrection.get(),
        audioChannels = audioChannels.get(),
        volumeBoostCap = volumeBoostCap.get().coerceIn(animeVolumeBoostCaps),
        filters = AnimeVideoFilters(
            brightness = filterBrightness.get(),
            contrast = filterContrast.get(),
            saturation = filterSaturation.get(),
            gamma = filterGamma.get(),
            hue = filterHue.get(),
        ).bounded(),
        debanding = debanding.get(),
        aspect = aspect.get(),
        screenshotSubtitles = screenshotSubtitles.get(),
        seekStep = seekStep.get().oneOf(animeSeekSteps, ANIME_DEFAULT_SEEK_STEP),
        introSkip = introSkip.get().coerceIn(animeIntroSkips),
        holdSpeedGesture = holdSpeedGesture.get(),
        centreTapGesture = centreTapGesture.get(),
        swipeSeekGesture = swipeSeekGesture.get(),
        swapLevelSides = swapLevelSides.get(),
        controlsTimeout = controlsTimeout.get().coerceIn(animeControlsTimeouts),
        orientation = orientation.get(),
        rememberBrightness = rememberBrightness.get(),
        rememberVolume = rememberVolume.get(),
        watchedPercent = watchedPercent.get().oneOf(animeWatchedPercents, ANIME_DEFAULT_WATCHED_PERCENT),
        keepWatchedPosition = keepWatchedPosition.get(),
    )

    fun set(settings: AnimePlayerSettings) {
        speed.set(settings.speed.bounded(0.25f, 3f, 1f))
        subtitleScale.set(settings.subtitleScale.bounded(0.5f, 2f, 1f))
        subtitleDelay.set(settings.subtitleDelay.bounded(-10f, 10f, 0f))
        secondSubtitleDelay.set(settings.secondSubtitleDelay.bounded(-10f, 10f, 0f))
        subtitleSpeed.set(nearestAnimeSubtitleSpeed(settings.subtitleSpeed))
        hardwareDecoding.set(settings.hardwareDecoding)
        seekGesture.set(settings.seekGesture)
        brightnessGesture.set(settings.brightnessGesture)
        volumeGesture.set(settings.volumeGesture)
        aniSkipMode.set(settings.aniSkipMode.name)
        aniSkipIntroDelay.set(settings.aniSkipIntroDelay.coerceIn(0, 30))
        aniSkipIgnoreWithChapters.set(settings.aniSkipIgnoreWithChapters)
        subtitleStyle.set(settings.subtitleStyle)
        hardwareDecoder.set(settings.hardwareDecoder)
        audioDelay.set(settings.audioDelay.bounded(-10f, 10f, 0f))
        pitchCorrection.set(settings.pitchCorrection)
        audioChannels.set(settings.audioChannels)
        volumeBoostCap.set(settings.volumeBoostCap.coerceIn(animeVolumeBoostCaps))
        val filters = settings.filters.bounded()
        filterBrightness.set(filters.brightness)
        filterContrast.set(filters.contrast)
        filterSaturation.set(filters.saturation)
        filterGamma.set(filters.gamma)
        filterHue.set(filters.hue)
        debanding.set(settings.debanding)
        aspect.set(settings.aspect)
        screenshotSubtitles.set(settings.screenshotSubtitles)
        seekStep.set(settings.seekStep.oneOf(animeSeekSteps, ANIME_DEFAULT_SEEK_STEP))
        introSkip.set(settings.introSkip.coerceIn(animeIntroSkips))
        holdSpeedGesture.set(settings.holdSpeedGesture)
        centreTapGesture.set(settings.centreTapGesture)
        swipeSeekGesture.set(settings.swipeSeekGesture)
        swapLevelSides.set(settings.swapLevelSides)
        controlsTimeout.set(settings.controlsTimeout.coerceIn(animeControlsTimeouts))
        orientation.set(settings.orientation)
        rememberBrightness.set(settings.rememberBrightness)
        rememberVolume.set(settings.rememberVolume)
        watchedPercent.set(settings.watchedPercent.oneOf(animeWatchedPercents, ANIME_DEFAULT_WATCHED_PERCENT))
        keepWatchedPosition.set(settings.keepWatchedPosition)
    }

    companion object {
        const val SUBTITLES_OFF = "off"
    }
}

private fun Float.bounded(min: Float, max: Float, fallback: Float): Float =
    if (isFinite()) coerceIn(min, max) else fallback

/** The value when it is one of [choices], else [fallback] (a restored or edited value outside the list). */
private fun Int.oneOf(choices: List<Int>, fallback: Int): Int = if (this in choices) this else fallback
