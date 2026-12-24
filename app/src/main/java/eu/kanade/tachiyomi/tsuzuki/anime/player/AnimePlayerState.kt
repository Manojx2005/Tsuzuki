package eu.kanade.tachiyomi.tsuzuki.anime.player

import eu.kanade.tachiyomi.animesource.model.TimeStamp
import tachiyomi.domain.items.episode.model.Episode

internal data class AnimePlayerState(
    val title: String = "",
    /** PLAYER-REDESIGN: the anime's source and cover, for episode thumbnails in the drawer and next-up card. */
    val sourceId: Long? = null,
    val coverUrl: String? = null,
    val episode: Episode? = null,
    val episodes: List<Episode> = emptyList(),
    val previous: Episode? = null,
    val next: Episode? = null,
    val position: Double = 0.0,
    val duration: Double = 0.0,
    val bufferedUntil: Double = 0.0,
    val qualities: List<Int> = emptyList(),
    val resolution: Int? = null,
    val autoplay: Boolean = true,
    val settings: AnimePlayerSettings = AnimePlayerSettings(),
    val tracks: List<AnimePlayerTrack> = emptyList(),
    val loading: Boolean = true,
    /**
     * False from each load until the video clock has moved (or playback is paused): the screen keeps the video
     * covered so the first frame mpv shows while its audio output starts never looks stuck (owner 2026-11-25).
     */
    val revealed: Boolean = false,
    val playing: Boolean = false,
    val ended: Boolean = false,
    val failed: Boolean = false,
    /** Why [failed] is set, for the error tile. */
    val error: Throwable? = null,
    val nextIn: Int? = null,
    val fallbackNotice: Int = 0,
    val aniSkipSegments: List<AniSkipSegment> = emptyList(),
    /** AY5: the file's own chapters (mpv `chapter-list`), read once the file has loaded. */
    val fileChapters: List<AnimeFileChapter> = emptyList(),
    /** AY5: the playing video's `Video.timestamps` from the source. */
    val timestamps: List<TimeStamp> = emptyList(),
    /** AY5: [fileChapters], [timestamps] and [aniSkipSegments] merged; see [mergeAnimeChapters]. */
    val chapters: List<AnimeChapter> = emptyList(),
    /** AY1: the episode's hosters and their loading state, for the quality sheet. */
    val hosters: List<AnimeHosterEntry> = emptyList(),
    /** AY4: mpv is waiting for data or a seek; [playing] stays true so the screen stays on. */
    val buffering: Boolean = false,
    /** A6.5: the episode goes to another app ("Play with"); the activity starts it and reports back. */
    val external: AnimeExternalLaunch? = null,
    /** Set while the viewer holds the picture: it plays at [ANIME_HOLD_SPEED] until they let go. */
    val holdingSpeed: Boolean = false,
    /** Loudness on top of full system volume, in per cent. */
    val volumeBoost: Int = 0,
    val sleepTimer: AnimeSleepTimer? = null,
    /** Seconds left on a timed [sleepTimer]; null for "end of episode". */
    val sleepSecondsLeft: Int? = null,
    /** mpv's statistics over the video; 0 is off. */
    val statisticsPage: Int = 0,
    /** Whether the video is taller than wide, for the "Follow the video" orientation; null until it is known. */
    val portraitVideo: Boolean? = null,
) {
    /** The speed the video really plays at. Holding never slows down a video that is already faster. */
    val playbackSpeed: Float
        get() = if (holdingSpeed) maxOf(ANIME_HOLD_SPEED, settings.speed) else settings.speed

    /**
     * The opening, ending or recap under the playhead. AniSkip segments only exist while AniSkip is on; a source's
     * own stamps are offered whatever the AniSkip mode (auto-skip still needs [AniSkipMode.AUTO]).
     */
    val activeAniSkip: AniSkipSegment?
        get() = if (loading || failed || ended) null else chapters.skipSegments().atPosition(position)

    /** The same state with [chapters] merged again from its inputs. */
    fun withMergedChapters(): AnimePlayerState =
        copy(chapters = mergeAnimeChapters(fileChapters, timestamps, aniSkipSegments, duration))
}
