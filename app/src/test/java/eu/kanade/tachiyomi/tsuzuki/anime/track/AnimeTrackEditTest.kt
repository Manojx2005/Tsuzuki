package eu.kanade.tachiyomi.tsuzuki.anime.track

import eu.kanade.tachiyomi.data.track.TrackerManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.track.anime.model.AnimeTrack

class AnimeTrackEditTest {
    @Test
    fun watchingMovesOtherListsToWatching() {
        val planned = track(AnimeTrackStatus.PLANNING, seen = 0.0, total = 12)
        assertEquals(
            AnimeTrackEdit(progress = 1, status = AnimeTrackStatus.WATCHING, startDate = TODAY),
            watchedAnimeEdit(planned, 1.0, TODAY),
        )
        val paused = track(AnimeTrackStatus.ON_HOLD, seen = 4.0, total = 12)
        assertEquals(
            AnimeTrackEdit(progress = 5, status = AnimeTrackStatus.WATCHING),
            watchedAnimeEdit(paused, 5.0, TODAY),
        )
        for (status in listOf(AnimeTrackStatus.WATCHING, AnimeTrackStatus.REWATCHING, AnimeTrackStatus.COMPLETED)) {
            assertEquals(AnimeTrackEdit(progress = 5), watchedAnimeEdit(track(status, seen = 4.0, total = 12), 5.0))
        }
    }

    @Test
    fun theLastEpisodeCompletesOnlyAKnownTotal() {
        assertEquals(
            AnimeTrackEdit(progress = 12, status = AnimeTrackStatus.COMPLETED, finishDate = TODAY),
            watchedAnimeEdit(track(AnimeTrackStatus.WATCHING, seen = 11.0, total = 12), 12.0, TODAY),
        )
        assertEquals(
            AnimeTrackEdit(progress = 12),
            watchedAnimeEdit(track(AnimeTrackStatus.WATCHING, seen = 11.0, total = 0), 12.0, TODAY),
        )
        assertNull(watchedAnimeEdit(track(AnimeTrackStatus.WATCHING, seen = 12.0, total = 12), 12.0, TODAY))
        assertNull(watchedAnimeEdit(track(AnimeTrackStatus.WATCHING, seen = 8.0, total = 12), 3.0, TODAY))
    }

    @Test
    fun aNumberPastTheTotalNeverCompletes() {
        // Season 2 listed as episodes 13 to 24, linked to an entry of 12.
        assertEquals(
            AnimeTrackEdit(progress = 12),
            watchedAnimeEdit(track(AnimeTrackStatus.WATCHING, seen = 0.0, total = 12), 13.0, TODAY),
        )
    }

    @Test
    fun datesAlreadySetStayAndServicesWithoutDatesGetNone() {
        val dated = track(AnimeTrackStatus.WATCHING, seen = 0.0, total = 1).copy(startDate = 5, finishDate = 6)
        val edit = AnimeTrackEdit(progress = 1, status = AnimeTrackStatus.COMPLETED)
        assertEquals(edit, watchedAnimeEdit(dated, 1.0, TODAY))
        assertEquals(edit, watchedAnimeEdit(dated.copy(startDate = 0, finishDate = 0), 1.0))
    }

    @Test
    fun editsByHandFillInWhatBelongsToThem() {
        val watching = track(AnimeTrackStatus.WATCHING, seen = 4.0, total = 12)
        assertEquals(
            AnimeTrackEdit(progress = 12, status = AnimeTrackStatus.COMPLETED),
            AnimeTrackEdit(status = AnimeTrackStatus.COMPLETED).resolveFor(watching),
        )
        assertEquals(
            AnimeTrackEdit(status = AnimeTrackStatus.COMPLETED),
            AnimeTrackEdit(status = AnimeTrackStatus.COMPLETED).resolveFor(watching.copy(totalEpisodes = 0)),
        )
        assertEquals(
            AnimeTrackEdit(progress = 12, status = AnimeTrackStatus.COMPLETED, finishDate = TODAY),
            AnimeTrackEdit(progress = 12).resolveFor(watching, TODAY),
        )
        assertNull(AnimeTrackEdit(progress = 3).resolveFor(watching, TODAY))
        assertEquals(AnimeTrackEdit(score = 0.0), AnimeTrackEdit(score = 0.0).resolveFor(watching, TODAY))
    }

    @Test
    fun watchedEpisodesCountUpToTheFirstGap() {
        assertEquals(0.0, continuousWatchedNumber(emptyList()))
        assertEquals(0.0, continuousWatchedNumber(listOf(episode(1.0, false), episode(2.0, true))))
        assertEquals(0.0, continuousWatchedNumber(listOf(episode(13.0, true), episode(14.0, true))))
        assertEquals(
            2.0,
            continuousWatchedNumber(listOf(episode(1.0, true), episode(2.0, true), episode(4.0, true))),
        )
        assertEquals(2.5, continuousWatchedNumber(listOf(episode(1.0, true), episode(2.0, true), episode(2.5, true))))
        assertEquals(
            3.0,
            continuousWatchedNumber(
                listOf(
                    episode(5.0, true),
                    episode(3.0, true),
                    episode(1.0, false), // the same episode from another group
                    episode(1.0, true),
                    episode(2.0, true),
                    episode(4.0, false),
                    episode(-1.0, false),
                    episode(0.0, false),
                ),
            ),
        )
    }

    private fun episode(number: Double, seen: Boolean) =
        Episode(animeId = 1, url = "/$number/$seen", name = "Episode", episodeNumber = number, seen = seen)

    private fun track(status: AnimeTrackStatus, seen: Double, total: Long) = AnimeTrack(
        animeId = 1,
        syncId = TrackerManager.ANILIST,
        remoteId = 31,
        title = "Title",
        remoteUrl = "https://example.com",
        lastEpisodeSeen = seen,
        totalEpisodes = total,
        status = status.idFor(TrackerManager.ANILIST),
    )

    private companion object {
        const val TODAY = 1_700_000_000_000L
    }
}
