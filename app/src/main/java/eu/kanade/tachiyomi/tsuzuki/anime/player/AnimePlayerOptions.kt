package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.content.pm.ActivityInfo
import kotlin.math.roundToInt

/*
 * Player options that map onto mpv properties, and the small decisions behind the player's gestures. No Android views
 * or mpv calls here, so all of it is unit tested.
 */

// Adapted from Aniyomi (Apache-2.0): app/src/main/java/eu/kanade/tachiyomi/ui/player/PlayerEnums.kt
/**
 * The kind of hardware decoding, used while [AnimePlayerSettings.hardwareDecoding] is on. That switch is older than
 * this choice and still means "not software", so settings and backups from before keep their meaning.
 */
internal enum class AnimeHardwareDecoder(val mpv: String) {
    AUTO("auto"),
    COPY("mediacodec-copy"),
    DIRECT("mediacodec"),
}

/** The one decoder choice the viewer sees: [AnimeHardwareDecoder] plus software. */
internal enum class AnimeDecoder { AUTO, HW, HW_PLUS, SOFTWARE }

internal val AnimePlayerSettings.decoder: AnimeDecoder
    get() = when {
        !hardwareDecoding -> AnimeDecoder.SOFTWARE
        hardwareDecoder == AnimeHardwareDecoder.COPY -> AnimeDecoder.HW
        hardwareDecoder == AnimeHardwareDecoder.DIRECT -> AnimeDecoder.HW_PLUS
        else -> AnimeDecoder.AUTO
    }

internal fun AnimePlayerSettings.withDecoder(decoder: AnimeDecoder): AnimePlayerSettings = when (decoder) {
    AnimeDecoder.AUTO -> copy(hardwareDecoding = true, hardwareDecoder = AnimeHardwareDecoder.AUTO)
    AnimeDecoder.HW -> copy(hardwareDecoding = true, hardwareDecoder = AnimeHardwareDecoder.COPY)
    AnimeDecoder.HW_PLUS -> copy(hardwareDecoding = true, hardwareDecoder = AnimeHardwareDecoder.DIRECT)
    AnimeDecoder.SOFTWARE -> copy(hardwareDecoding = false)
}

/** mpv's `hwdec` value. */
internal val AnimePlayerSettings.hwdec: String
    get() = if (hardwareDecoding) hardwareDecoder.mpv else "no"

// Adapted from Aniyomi (Apache-2.0): app/src/main/java/eu/kanade/tachiyomi/ui/player/settings/AudioPreferences.kt
/**
 * mpv's `audio-channels`, and the `af` filter that swaps the two sides. [AUTO_SAFE] is mpv's own default, which is
 * what the player always used.
 */
internal enum class AnimeAudioChannels(val mpv: String, val filter: String = "") {
    AUTO_SAFE("auto-safe"),
    AUTO("auto"),
    MONO("mono"),
    STEREO("stereo"),
    REVERSE_STEREO("auto-safe", "pan=[stereo|c0=c1|c1=c0]"),
}

internal enum class AnimeDebanding { NONE, CPU, GPU }

internal enum class AnimeVideoAspect { FIT, CROP, STRETCH }

/** mpv's picture controls, each -100..100 with 0 as "unchanged". */
internal data class AnimeVideoFilters(
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val gamma: Int = 0,
    val hue: Int = 0,
) {
    fun bounded() = AnimeVideoFilters(
        brightness = brightness.coerceIn(RANGE),
        contrast = contrast.coerceIn(RANGE),
        saturation = saturation.coerceIn(RANGE),
        gamma = gamma.coerceIn(RANGE),
        hue = hue.coerceIn(RANGE),
    )

    companion object {
        val RANGE = -100..100
        const val STEP = 5
    }
}

/**
 * The mpv properties behind the audio and video options. mpv's `gradfun` filter reads frames from normal memory, which
 * only the copying hardware decoder and the software one give it; with the others it would stop the picture, so CPU
 * debanding is left out there.
 */
internal fun animeMpvOptions(settings: AnimePlayerSettings): List<Pair<String, String>> {
    val filters = settings.filters.bounded()
    val cpuFrames = settings.decoder == AnimeDecoder.HW || settings.decoder == AnimeDecoder.SOFTWARE
    return listOf(
        "audio-delay" to settings.audioDelay.toString(),
        "audio-pitch-correction" to settings.pitchCorrection.mpvFlag(),
        "audio-channels" to settings.audioChannels.mpv,
        "af" to settings.audioChannels.filter,
        "volume-max" to (100 + settings.volumeBoostCap).toString(),
        "brightness" to filters.brightness.toString(),
        "contrast" to filters.contrast.toString(),
        "saturation" to filters.saturation.toString(),
        "gamma" to filters.gamma.toString(),
        "hue" to filters.hue.toString(),
        "vf" to if (settings.debanding == AnimeDebanding.CPU && cpuFrames) "gradfun=radius=12" else "",
        "deband" to (settings.debanding == AnimeDebanding.GPU).mpvFlag(),
        "panscan" to if (settings.aspect == AnimeVideoAspect.CROP) "1.0" else "0.0",
    )
}

/**
 * What to send for [next]. Without a [previous] the defaults are the baseline, so an option the viewer never touched is
 * never sent and their mpv.conf keeps its say.
 */
internal fun changedAnimeMpvOptions(
    previous: AnimePlayerSettings?,
    next: AnimePlayerSettings,
): List<Pair<String, String>> {
    val before = animeMpvOptions(previous ?: AnimePlayerSettings()).toMap()
    return animeMpvOptions(next).filter { (name, value) -> before[name] != value }
}

/** mpv's `video-aspect-override`: the screen's own shape for Stretch, -1 (the video's shape) otherwise. */
internal fun animeAspectOverride(aspect: AnimeVideoAspect, width: Int, height: Int): Double =
    if (aspect == AnimeVideoAspect.STRETCH && width > 0 && height > 0) width.toDouble() / height else -1.0

private fun Boolean.mpvFlag() = if (this) "yes" else "no"

/** How the player turns the screen. [LANDSCAPE] is what it always did. */
internal enum class AnimePlayerOrientation { LANDSCAPE, PORTRAIT, VIDEO, FREE }

/** The Android orientation for [orientation], or null while a video's shape ([portraitVideo]) is not known yet. */
internal fun animeOrientationRequest(orientation: AnimePlayerOrientation, portraitVideo: Boolean?): Int? =
    when (orientation) {
        AnimePlayerOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        AnimePlayerOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        AnimePlayerOrientation.FREE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
        AnimePlayerOrientation.VIDEO -> when (portraitVideo) {
            null -> null
            true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            false -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

internal val animeSeekSteps = listOf(5, 10, 15, 20, 30)
internal const val ANIME_DEFAULT_SEEK_STEP = 10

/** The opening skip buttons, in seconds; an opening is usually 85–90 s. */
internal val animeIntroSkips = 10..180
internal const val ANIME_DEFAULT_INTRO_SKIP = 85
internal const val ANIME_INTRO_SKIP_STEP = 5

internal val animeControlsTimeouts = 1..10
internal const val ANIME_DEFAULT_CONTROLS_TIMEOUT = 3

/** Per cent of an episode that counts as watched. */
internal val animeWatchedPercents = listOf(70, 75, 80, 85, 90, 95, 100)
internal const val ANIME_DEFAULT_WATCHED_PERCENT = 85

internal val animeVolumeBoostCaps = 0..200
internal const val ANIME_VOLUME_BOOST_STEP = 10

/** The speed while a finger is held on the video. */
internal const val ANIME_HOLD_SPEED = 2f

internal val animeSpeeds = 0.25f..3f

/** One 0.05 step faster or slower. Counted in twentieths, so repeated steps never drift to 1.0999999. */
internal fun stepAnimeSpeed(speed: Float, faster: Boolean): Float =
    (((speed * 20).roundToInt() + if (faster) 1 else -1) / 20f).coerceIn(animeSpeeds)

/** One 0.05 s step of the audio delay, counted the same way. */
internal fun stepAnimeAudioDelay(delay: Float, later: Boolean): Float =
    (((delay * 20).roundToInt() + if (later) 1 else -1) / 20f).coerceIn(-10f, 10f)

internal enum class AnimeTapZone { BACK, CENTRE, FORWARD }

// Adapted from Aniyomi (Apache-2.0): app/src/main/java/eu/kanade/tachiyomi/ui/player/controls/GestureHandler.kt
/** Which part of the video a double tap landed on; the middle fifth counts only when it has a use ([centre]). */
internal fun animeTapZone(x: Float, width: Int, centre: Boolean): AnimeTapZone = when {
    centre && x >= width * 2f / 5 && x < width * 3f / 5 -> AnimeTapZone.CENTRE
    x >= width / 2f -> AnimeTapZone.FORWARD
    else -> AnimeTapZone.BACK
}

/** Seconds of video per pixel of a sideways swipe, as in Aniyomi. */
private const val SWIPE_SECONDS_PER_PIXEL = 0.15

/** Where a sideways swipe of [pixels] from [start] lands. */
internal fun animeSwipeTarget(start: Double, pixels: Float, duration: Double): Double =
    if (duration > 0) (start + pixels * SWIPE_SECONDS_PER_PIXEL).coerceIn(0.0, duration) else start

/** The system volume (0..1) and mpv boost (per cent on top) for one volume swipe position. */
internal data class AnimeVolumeLevel(val stream: Float, val boost: Int)

/**
 * A volume swipe runs through the system volume first and goes on into mpv's boost up to [cap]. [start] and [delta]
 * are on one scale: 1 is the full system volume, 1.5 is that plus a 50 per cent boost.
 */
internal fun animeVolumeLevel(start: Float, delta: Float, cap: Int): AnimeVolumeLevel {
    val limit = 1f + cap.coerceIn(animeVolumeBoostCaps) / 100f
    val level = (start + delta).coerceIn(0f, limit)
    return AnimeVolumeLevel(level.coerceAtMost(1f), ((level - 1f).coerceAtLeast(0f) * 100).roundToInt())
}

/**
 * The language of a subtitle or audio file the viewer picked, from names like "Show 01.en.srt". Only the part before
 * the extension is read: words in a title ("Sun", "Her") are language codes too.
 */
internal fun animeAddedTrackLanguage(fileName: String): String? =
    normalizeAnimeLanguage(fileName.substringBeforeLast('.', "").substringAfterLast('.', "").ifBlank { null })
