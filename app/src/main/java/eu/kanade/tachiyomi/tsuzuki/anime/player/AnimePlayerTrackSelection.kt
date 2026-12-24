package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.os.ParcelFileDescriptor
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun AnimePlayerModel.setTrack(kind: AnimeTrackKind, track: AnimePlayerTrack?) {
    if (!initialized || state.value.loading || state.value.failed) return
    val added = addedTracks.filter { it.kind == kind }
    added.forEach { it.selected = track != null && it.id == track.id }
    if (added.any { it.selected }) {
        // The viewer's own file belongs to this episode only: nothing to remember for the show.
        backend.selectTrack(kind, track?.id)
        refreshTracks()
        return
    }
    val value = track?.preferenceKey ?: if (kind == AnimeTrackKind.SUBTITLE) {
        AnimePlayerPreferences.SUBTITLES_OFF
    } else {
        ""
    }
    val animeId = state.value.episode?.animeId
    if (animeId == null) {
        directTrackOverrides[kind] = value
    } else {
        playerPreferences.trackOverride(animeId, kind).set(value)
    }
    backend.selectTrack(kind, track?.id)
    refreshTracks()
}

/** The second subtitle, or null for none. Remembered per show, except for a file the viewer added. */
internal fun AnimePlayerModel.setSecondSubtitle(track: AnimePlayerTrack?) {
    val current = state.value
    if (!initialized || extras == null || current.loading || current.failed || track?.selected == true) return
    if (track == null || addedTracks.none { it.kind == AnimeTrackKind.SUBTITLE && it.id == track.id }) {
        secondSubtitle = track?.preferenceKey.orEmpty()
    }
    extras.selectSecondSubtitle(track?.id)
    refreshTracks()
}

private var AnimePlayerModel.secondSubtitle: String
    get() = state.value.episode?.let { playerPreferences.secondSubtitle(it.animeId).get() } ?: directSecondSubtitle
    set(value) {
        val animeId = state.value.episode?.animeId
        if (animeId == null) directSecondSubtitle = value else playerPreferences.secondSubtitle(animeId).set(value)
    }

/** Gives mpv every picked file it doesn't have yet. While a stream is loading, [onLoaded] calls this again. */
internal fun AnimePlayerModel.addPickedTracks() {
    val target = extras ?: return
    if (state.value.loading || state.value.failed || addTracksJob?.isActive == true) return
    if (addedTracks.none { it.id == null }) return
    val video = currentVideo
    addTracksJob = viewModelScope.launch {
        while (true) {
            val track = addedTracks.firstOrNull { it.id == null } ?: break
            var descriptor: ParcelFileDescriptor? = null
            try {
                withContext(Dispatchers.IO) {
                    try {
                        descriptor = context.contentResolver.openFileDescriptor(track.file, "r")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        AnimeLog.w("could not open an added ${track.kind.mpvType} file", e)
                    }
                }
                if (track !in addedTracks || currentVideo !== video || state.value.loading) return@launch
                track.id = descriptor?.let { file ->
                    descriptor = null // The backend owns it from this call on.
                    target.addTrackFile(track.kind, file, track.name)
                }
            } finally {
                runCatching { descriptor?.close() }
            }
            if (track.id == null) {
                addedTracks -= track
                notice(R.string.tsz_anime_player_add_failed)
            }
        }
        refreshTracks()
    }
}

internal fun AnimePlayerModel.refreshTracks() {
    val tracks = backend.tracks()
    val animeId = state.value.episode?.animeId
    var mainSubtitle = tracks.firstOrNull { it.kind == AnimeTrackKind.SUBTITLE && it.selected }?.id
    for (kind in AnimeTrackKind.entries) {
        val current = tracks.firstOrNull { it.kind == kind && it.selected }
        // A file the viewer added and chose stays chosen, whatever the saved language would pick.
        val added = addedTracks.firstOrNull { it.kind == kind && it.selected && it.id != null }
        if (added != null) {
            if (added.id != current?.id) backend.selectTrack(kind, added.id)
            if (kind == AnimeTrackKind.SUBTITLE) mainSubtitle = added.id
            continue
        }
        val override = animeId?.let { playerPreferences.trackOverride(it, kind).get() }
            ?: directTrackOverrides[kind]
        val legacy = when (kind) {
            AnimeTrackKind.AUDIO -> playerPreferences.preferredAudio.get()
            AnimeTrackKind.SUBTITLE -> playerPreferences.preferredSubtitle.get()
        }
        val languages = animeLanguageOrder(playerPreferences.languages(kind).get(), kind)
        val choice = chooseAnimeTrack(kind, tracks, override, languages, legacy) ?: continue
        if (choice.track?.id != current?.id) backend.selectTrack(kind, choice.track?.id)
        if (kind == AnimeTrackKind.SUBTITLE) mainSubtitle = choice.track?.id
    }
    val second = secondSubtitle
    if (second.isNotBlank() && tracks.none { it.secondary }) {
        tracks.firstOrNull {
            it.kind == AnimeTrackKind.SUBTITLE && it.id != mainSubtitle && it.preferenceKey == second
        }?.let { extras?.selectSecondSubtitle(it.id) }
    }
    mutableState.update { it.copy(tracks = tracks) }
}
