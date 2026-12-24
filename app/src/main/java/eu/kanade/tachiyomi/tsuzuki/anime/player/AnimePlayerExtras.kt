package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.os.ParcelFileDescriptor

/**
 * What the bundled mpv player can do beyond [eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimePlayerBackend]. A backend
 * without it still plays; the model leaves these controls without effect.
 */
internal interface AnimePlayerExtras {
    /**
     * Adds a subtitle or audio file the viewer picked to the video that is playing and returns its track id, or null
     * when mpv can't read it. The backend owns [file] from here on and closes it with the video.
     */
    fun addTrackFile(kind: AnimeTrackKind, file: ParcelFileDescriptor, name: String): Int?

    /** Shows a second subtitle above the main one, or none. */
    fun selectSecondSubtitle(id: Int?)

    /** Per cent of loudness on top of full volume; 0 is none. */
    fun setVolumeBoost(percent: Int)

    /** mpv's statistics over the video: 0 hides them, 1..[ANIME_STATISTICS_PAGES] shows that page. */
    fun showStatistics(page: Int)

    /** Whether the video is taller than it is wide, or null before its first frame. */
    fun isPortraitVideo(): Boolean?
}

/** The pages worth showing on a phone: general, frame timings and the demuxer cache (page 4 lists key bindings). */
internal const val ANIME_STATISTICS_PAGES = 3
