package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.content.pm.ActivityInfo
import eu.kanade.tachiyomi.tsuzuki.anime.ANIME_SEEN_FRACTION
import eu.kanade.tachiyomi.tsuzuki.anime.AnimePlaybackCheckpoint
import eu.kanade.tachiyomi.tsuzuki.anime.animeEpisodeSeen
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class AnimePlayerOptionsTest {
    private val defaults = AnimePlayerSettings()

    private fun options(settings: AnimePlayerSettings) = animeMpvOptions(settings).toMap()

    @Test
    fun `nothing is sent while every option is at its default`() {
        assertEquals(emptyList<Pair<String, String>>(), changedAnimeMpvOptions(null, defaults))
        assertEquals(defaults, AnimePlayerPreferences(InMemoryPreferenceStore()).get())
    }

    @Test
    fun `only changed options are sent, and going back to the default is a change`() {
        val louder = defaults.copy(volumeBoostCap = 50)
        assertEquals(listOf("volume-max" to "150"), changedAnimeMpvOptions(null, louder))
        assertEquals(emptyList<Pair<String, String>>(), changedAnimeMpvOptions(louder, louder))
        assertEquals(listOf("volume-max" to "100"), changedAnimeMpvOptions(louder, defaults))
    }

    @Test
    fun `new settings survive a reload and are bounded`() {
        val store = InMemoryPreferenceStore()
        val chosen = defaults.copy(
            hardwareDecoder = AnimeHardwareDecoder.COPY,
            audioDelay = -0.35f,
            pitchCorrection = false,
            audioChannels = AnimeAudioChannels.MONO,
            volumeBoostCap = 80,
            filters = AnimeVideoFilters(brightness = 10, contrast = -20, saturation = 30, gamma = -40, hue = 50),
            debanding = AnimeDebanding.GPU,
            aspect = AnimeVideoAspect.CROP,
            screenshotSubtitles = true,
            seekStep = 30,
            introSkip = 90,
            holdSpeedGesture = true,
            centreTapGesture = true,
            swipeSeekGesture = true,
            swapLevelSides = true,
            controlsTimeout = 6,
            orientation = AnimePlayerOrientation.VIDEO,
            rememberBrightness = true,
            rememberVolume = true,
            watchedPercent = 95,
            keepWatchedPosition = true,
            subtitleStyle = AnimeSubtitleStyle(italic = true),
        )
        AnimePlayerPreferences(store).set(chosen)
        assertEquals(chosen, AnimePlayerPreferences(store).get())

        AnimePlayerPreferences(store).set(
            chosen.copy(
                audioDelay = Float.NaN,
                volumeBoostCap = 900,
                filters = AnimeVideoFilters(brightness = 500, hue = -500),
                seekStep = 7,
                introSkip = 1,
                controlsTimeout = 0,
                watchedPercent = 3,
            ),
        )
        val bounded = AnimePlayerPreferences(store).get()
        assertEquals(0f, bounded.audioDelay)
        assertEquals(200, bounded.volumeBoostCap)
        assertEquals(AnimeVideoFilters(brightness = 100, hue = -100), bounded.filters)
        assertEquals(ANIME_DEFAULT_SEEK_STEP, bounded.seekStep)
        assertEquals(10, bounded.introSkip)
        assertEquals(1, bounded.controlsTimeout)
        assertEquals(ANIME_DEFAULT_WATCHED_PERCENT, bounded.watchedPercent)
    }

    @Test
    fun `values changed in storage are bounded when read`() {
        val store = InMemoryPreferenceStore()
        store.getInt("tsuzuki_anime_player_seek_step", 10).set(-60)
        store.getInt("tsuzuki_anime_player_volume_boost_cap", 0).set(5000)
        store.getInt("tsuzuki_anime_player_watched_percent", 85).set(0)
        val read = AnimePlayerPreferences(store).get()
        assertEquals(ANIME_DEFAULT_SEEK_STEP, read.seekStep)
        assertEquals(200, read.volumeBoostCap)
        assertEquals(ANIME_DEFAULT_WATCHED_PERCENT, read.watchedPercent)
    }

    @Test
    fun `the old hardware switch keeps its meaning`() {
        val store = InMemoryPreferenceStore()
        assertEquals(AnimeDecoder.AUTO, AnimePlayerPreferences(store).get().decoder)
        assertEquals("auto", AnimePlayerPreferences(store).get().hwdec)
        store.getBoolean("tsuzuki_anime_player_hardware_decode", true).set(false)
        assertEquals(AnimeDecoder.SOFTWARE, AnimePlayerPreferences(store).get().decoder)
        assertEquals("no", AnimePlayerPreferences(store).get().hwdec)
    }

    @Test
    fun `every decoder choice reads back as itself`() {
        val software = defaults.withDecoder(AnimeDecoder.SOFTWARE)
        AnimeDecoder.entries.forEach { assertEquals(it, software.withDecoder(it).decoder) }
        assertEquals("mediacodec-copy", defaults.withDecoder(AnimeDecoder.HW).hwdec)
        assertEquals("mediacodec", defaults.withDecoder(AnimeDecoder.HW_PLUS).hwdec)
    }

    @Test
    fun `reversed stereo is a filter on the normal channels`() {
        val reversed = options(defaults.copy(audioChannels = AnimeAudioChannels.REVERSE_STEREO))
        assertEquals("auto-safe", reversed["audio-channels"])
        assertEquals("pan=[stereo|c0=c1|c1=c0]", reversed["af"])
        val mono = options(defaults.copy(audioChannels = AnimeAudioChannels.MONO))
        assertEquals("mono", mono["audio-channels"])
        assertEquals("", mono["af"])
    }

    @Test
    fun `CPU debanding only runs where mpv has the frames in memory`() {
        val cpu = defaults.copy(debanding = AnimeDebanding.CPU)
        assertEquals("", options(cpu)["vf"])
        assertEquals("", options(cpu.withDecoder(AnimeDecoder.HW_PLUS))["vf"])
        assertEquals("gradfun=radius=12", options(cpu.withDecoder(AnimeDecoder.HW))["vf"])
        assertEquals("gradfun=radius=12", options(cpu.withDecoder(AnimeDecoder.SOFTWARE))["vf"])
        assertEquals("no", options(cpu)["deband"])
        assertEquals("yes", options(defaults.copy(debanding = AnimeDebanding.GPU))["deband"])
    }

    @Test
    fun `picture size maps to panscan and the aspect override`() {
        assertEquals("0.0", options(defaults)["panscan"])
        assertEquals("1.0", options(defaults.copy(aspect = AnimeVideoAspect.CROP))["panscan"])
        assertEquals("0.0", options(defaults.copy(aspect = AnimeVideoAspect.STRETCH))["panscan"])
        assertEquals(2.0, animeAspectOverride(AnimeVideoAspect.STRETCH, 2000, 1000))
        assertEquals(-1.0, animeAspectOverride(AnimeVideoAspect.STRETCH, 0, 0))
        assertEquals(-1.0, animeAspectOverride(AnimeVideoAspect.CROP, 2000, 1000))
        assertEquals(-1.0, animeAspectOverride(AnimeVideoAspect.FIT, 2000, 1000))
    }

    @Test
    fun `orientation follows the setting, and the video only once its shape is known`() {
        fun request(orientation: AnimePlayerOrientation, portrait: Boolean? = null) =
            animeOrientationRequest(orientation, portrait)
        val landscape = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val portrait = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        assertEquals(landscape, request(AnimePlayerOrientation.LANDSCAPE, portrait = true))
        assertEquals(portrait, request(AnimePlayerOrientation.PORTRAIT, portrait = false))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR, request(AnimePlayerOrientation.FREE))
        assertNull(request(AnimePlayerOrientation.VIDEO))
        assertEquals(portrait, request(AnimePlayerOrientation.VIDEO, portrait = true))
        assertEquals(landscape, request(AnimePlayerOrientation.VIDEO, portrait = false))
    }

    @Test
    fun `small steps never drift and stop at the ends`() {
        var speed = 1f
        repeat(5) { speed = stepAnimeSpeed(speed, faster = true) }
        assertEquals(1.25f, speed)
        repeat(5) { speed = stepAnimeSpeed(speed, faster = false) }
        assertEquals(1f, speed)
        assertEquals(3f, stepAnimeSpeed(3f, faster = true))
        assertEquals(0.25f, stepAnimeSpeed(0.25f, faster = false))

        var delay = 0f
        repeat(3) { delay = stepAnimeAudioDelay(delay, later = false) }
        assertEquals(-0.15f, delay)
        repeat(3) { delay = stepAnimeAudioDelay(delay, later = true) }
        assertEquals(0f, delay)
        assertEquals(10f, stepAnimeAudioDelay(10f, later = true))
    }

    @Test
    fun `the middle of the video is a zone only when it has a use`() {
        assertEquals(AnimeTapZone.BACK, animeTapZone(100f, 1000, centre = true))
        assertEquals(AnimeTapZone.CENTRE, animeTapZone(500f, 1000, centre = true))
        assertEquals(AnimeTapZone.FORWARD, animeTapZone(600f, 1000, centre = true))
        assertEquals(AnimeTapZone.BACK, animeTapZone(499f, 1000, centre = false))
        assertEquals(AnimeTapZone.FORWARD, animeTapZone(500f, 1000, centre = false))
    }

    @Test
    fun `a sideways swipe stays inside the video`() {
        assertEquals(115.0, animeSwipeTarget(100.0, 100f, 1400.0), 0.001)
        assertEquals(0.0, animeSwipeTarget(5.0, -1000f, 1400.0), 0.001)
        assertEquals(1400.0, animeSwipeTarget(1390.0, 1000f, 1400.0), 0.001)
        assertEquals(5.0, animeSwipeTarget(5.0, 1000f, 0.0), 0.001)
    }

    @Test
    fun `a volume swipe goes on into the boost only up to the limit`() {
        assertEquals(AnimeVolumeLevel(1f, 0), animeVolumeLevel(0.8f, 0.6f, cap = 0))
        assertEquals(AnimeVolumeLevel(1f, 40), animeVolumeLevel(0.8f, 0.6f, cap = 50))
        assertEquals(AnimeVolumeLevel(1f, 50), animeVolumeLevel(1f, 2f, cap = 50))
        assertEquals(AnimeVolumeLevel(0.5f, 0), animeVolumeLevel(1.25f, -0.75f, cap = 50))
        assertEquals(AnimeVolumeLevel(0f, 0), animeVolumeLevel(0.5f, -2f, cap = 50))
    }

    @Test
    fun `holding plays at double speed but never slower than now`() {
        val state = AnimePlayerState(settings = defaults.copy(speed = 1.25f))
        assertEquals(1.25f, state.playbackSpeed)
        assertEquals(ANIME_HOLD_SPEED, state.copy(holdingSpeed = true).playbackSpeed)
        val fast = state.copy(settings = defaults.copy(speed = 2.5f), holdingSpeed = true)
        assertEquals(2.5f, fast.playbackSpeed)
    }

    @Test
    fun `an added file takes its language from the part before the extension`() {
        assertEquals("en", animeAddedTrackLanguage("Show 01.en.srt"))
        assertEquals("ja", animeAddedTrackLanguage("Show 01.jpn.ass"))
        assertNull(animeAddedTrackLanguage("Show 01.srt"))
        assertNull(animeAddedTrackLanguage("subtitles"))
    }

    @Test
    fun `the watched share follows the setting`() {
        assertEquals(ANIME_SEEN_FRACTION, ANIME_DEFAULT_WATCHED_PERCENT / 100.0)
        assertEquals(ANIME_SEEN_FRACTION, AnimePlaybackCheckpoint(1.0, 2.0, 1).seenFraction)
        assertTrue(animeEpisodeSeen(850.0, 1000.0))
        assertFalse(animeEpisodeSeen(849.0, 1000.0))
        assertFalse(animeEpisodeSeen(850.0, 1000.0, fraction = 0.95))
        assertTrue(animeEpisodeSeen(700.0, 1000.0, fraction = 0.7))
        assertTrue(animeEpisodeSeen(1000.0, 1000.0, fraction = 1.0))
        assertFalse(animeEpisodeSeen(999.0, 1000.0, fraction = 1.0))
    }

    @Test
    fun `a watched episode keeps its position only when asked to`() {
        assertEquals(0.0, animeResumeStart(saved = 600.0, seen = true, knownDuration = 1420.0))
        assertEquals(600.0, animeResumeStart(saved = 600.0, seen = true, knownDuration = 1420.0, keepSeen = true))
        // Still nothing to go back to at the very end.
        assertEquals(0.0, animeResumeStart(saved = 1418.0, seen = true, knownDuration = 1420.0, keepSeen = true))
    }
}
