package eu.kanade.tachiyomi.tsuzuki.anime.track

import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.track.simkl.Simkl
import eu.kanade.tachiyomi.tsuzuki.track.offersTracking
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.track.anime.model.AnimeTrack
import tachiyomi.domain.track.anime.repository.AnimeTrackRepository
import java.io.IOException
import java.time.LocalDate

internal class AnimeTracking(
    private val trackers: TrackerManager,
    private val tracks: AnimeTrackRepository,
    preferences: PreferenceStore,
    private val trackPreferences: TrackPreferences,
    /** P3.1b: takes over what a service has as watched, after its entry was read or linked. */
    private val pullWatched: suspend (AnimeTrack) -> Unit = {},
) {
    val autoUpdate = preferences.getBoolean("tsuzuki_anime_auto_update_track", true)
    val airing = AnimeAiringSchedule(preferences)
    private val writes = Mutex()

    val services: List<Tracker>
        get() = listOf(
            trackers.aniList,
            trackers.myAnimeList,
            trackers.kitsu,
            Simkl.instance,
            trackers.shikimori,
            trackers.bangumi,
        )

    fun observe(animeId: Long) = tracks.subscribeByAnimeId(animeId)

    suspend fun canAutoUpdate(animeId: Long) =
        autoUpdate.get() && services.any { it.isLoggedIn } &&
            tracks.awaitByAnimeId(animeId).any { track -> services.any { it.id == track.syncId && it.isLoggedIn } }

    /** P3.1a, as for books: whether adding this show to the library opens its tracking sheet. */
    suspend fun offersOnAdding(animeId: Long): Boolean = offersTracking(
        enabled = trackPreferences.trackOnAddingToLibrary.get(),
        signedIn = services.filter { it.isLoggedIn }.mapTo(hashSetOf()) { it.id },
        linked = tracks.awaitByAnimeId(animeId).mapTo(hashSetOf()) { it.syncId },
    )

    suspend fun search(trackerId: Long, query: String): List<AnimeTrackSearch> =
        checkNotNull(provider(trackerId)).search(query)

    /**
     * Links the anime to [result]. As for books, episodes already watched here ([watched], the last one without a gap)
     * are sent when the service is behind. [isPrivate] is only ever switched on: a normal link leaves an entry that is
     * already private as it is.
     */
    suspend fun bind(
        animeId: Long,
        trackerId: Long,
        result: AnimeTrackSearch,
        isPrivate: Boolean = false,
        watched: Double = 0.0,
    ) = writes.withLock {
        val api = checkNotNull(provider(trackerId))
        val candidate = result.track(animeId, trackerId)
        val existing = api.entry(candidate)
        val progress = watchedAnimeEdit(existing ?: candidate, watched)
        val hide = true.takeIf { isPrivate && existing?.isPrivate != true }
        val current = if (existing == null) {
            val edit = progress ?: AnimeTrackEdit(status = AnimeTrackStatus.PLANNING)
            api.update(candidate, edit.copy(isPrivate = hide))
        } else {
            tracks.upsert(existing)
            val edit = (progress ?: AnimeTrackEdit()).copy(isPrivate = hide)
            if (edit == AnimeTrackEdit()) existing else api.update(existing, edit)
        }
        tracks.upsert(current)
        // A6.6: a new AniList binding shows its next airing time at once instead of after the next update.
        if (trackerId == trackers.aniList.id) {
            try {
                airing.put(animeId, trackers.aniList.anime.nextAiring(current.remoteId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The next library update tries again.
                AnimeLog.w("No airing time from AniList (${e.javaClass.simpleName})")
            }
        }
        pullWatched(current)
    }

    suspend fun edit(selected: AnimeTrack, edit: AnimeTrackEdit) = writes.withLock {
        val api = checkNotNull(provider(selected.syncId))
        val current = checkNotNull(
            tracks.awaitByAnimeId(selected.animeId).firstOrNull {
                it.syncId == selected.syncId && it.remoteId == selected.remoteId
            },
        )
        // Progress only goes up from what the service has now, so read it first.
        val readFirst = edit.progress != null || current.syncId in READ_BEFORE_EDIT
        val latest = if (readFirst) checkNotNull(api.entry(current)) else current
        val changes = edit.resolveFor(latest, today(current.syncId))
        tracks.upsert(if (changes == null) latest else api.update(latest, changes))
    }

    /** Whether [unlink] can also take the anime off the list on this service. */
    fun canDeleteRemote(trackerId: Long): Boolean = provider(trackerId)?.canDelete == true

    /** With [deleteRemote] the entry on the service goes first; if that fails, the link stays. */
    suspend fun unlink(track: AnimeTrack, deleteRemote: Boolean = false) = writes.withLock {
        val current = tracks.awaitByAnimeId(track.animeId).firstOrNull { it.syncId == track.syncId }
        if (current == null || current.remoteId != track.remoteId) return@withLock
        if (deleteRemote) {
            val api = checkNotNull(provider(track.syncId))
            api.entry(current)?.let { api.delete(it) }
        }
        tracks.delete(track.animeId, track.syncId)
    }

    /** Reads every linked service; one that fails doesn't keep the others from updating. */
    suspend fun refresh(animeId: Long): Unit = writes.withLock {
        var failure: Exception? = null
        for (local in tracks.awaitByAnimeId(animeId)) {
            val api = provider(local.syncId) ?: continue
            try {
                api.entry(local)?.let {
                    tracks.upsert(it)
                    pullWatched(it)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = failure ?: e
            }
        }
        failure?.let { throw it }
    }

    /**
     * A6.6: store AniList's next airing episode for [animeId] when it is bound to AniList (logged in); clears it
     * when the binding is gone or AniList has nothing scheduled. Errors keep the last stored value.
     */
    suspend fun refreshAiring(animeId: Long) {
        val track = tracks.awaitByAnimeId(animeId).firstOrNull { it.syncId == trackers.aniList.id }
        if (track == null || !trackers.aniList.isLoggedIn) {
            airing.put(animeId, null)
            return
        }
        airing.put(animeId, trackers.aniList.anime.nextAiring(track.remoteId))
    }

    suspend fun syncProgress(animeId: Long, number: Double): Boolean = writes.withLock {
        var retry = false
        for (local in tracks.awaitByAnimeId(animeId)) {
            val api = provider(local.syncId) ?: continue
            try {
                val remote = api.entry(local) ?: continue
                val changes = watchedAnimeEdit(remote, number, today(local.syncId))?.let {
                    // Simkl moves the anime between its lists by itself when episodes arrive.
                    if (local.syncId == Simkl.SIMKL_ID) AnimeTrackEdit(progress = it.progress) else it
                }
                tracks.upsert(if (changes == null) remote else api.update(remote, changes))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                retry = true
            } catch (e: HttpException) {
                retry = retry || e.code == 429 || e.code in 500..599
            } catch (e: Exception) {
                // Provider errors may include account data. Do not log payloads or credentials.
                AnimeLog.w("Tracker ${local.syncId} did not take the progress (${e.javaClass.simpleName})")
            }
        }
        retry
    }

    private fun provider(id: Long): AnimeTrackerApi? = when {
        id == trackers.aniList.id && trackers.aniList.isLoggedIn -> trackers.aniList.anime
        id == trackers.myAnimeList.id && trackers.myAnimeList.isLoggedIn -> trackers.myAnimeList.anime
        id == trackers.kitsu.id && trackers.kitsu.isLoggedIn -> trackers.kitsu.anime
        id == Simkl.SIMKL_ID && Simkl.instance.isLoggedIn -> Simkl.instance.anime
        id == trackers.shikimori.id && trackers.shikimori.isLoggedIn -> trackers.shikimori.anime
        id == trackers.bangumi.id && trackers.bangumi.isLoggedIn -> trackers.bangumi.anime
        else -> null
    }

    /** Today, for services that keep start and finish dates. */
    private fun today(trackerId: Long): Long? {
        val service = services.firstOrNull { it.id == trackerId }
        return if (service?.supportsReadingDates == true) LocalDate.now().toTrackDate() else null
    }

    private companion object {
        val READ_BEFORE_EDIT = setOf(TrackerManager.KITSU, SHIKIMORI_ID, BANGUMI_ID)
    }
}

/** Services with start and finish dates in the tracking sheet; for Simkl they are kept in the app only. */
internal val Tracker.showsAnimeDates: Boolean get() = supportsReadingDates || id == Simkl.SIMKL_ID
