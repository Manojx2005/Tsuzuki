package eu.kanade.tachiyomi.tsuzuki.anime.ui

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeDisplay
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.refreshAndDownloadNew
import eu.kanade.tachiyomi.tsuzuki.anime.toSourceAnime
import eu.kanade.tachiyomi.tsuzuki.error.ErrorCopy
import eu.kanade.tachiyomi.tsuzuki.error.errorCopyForUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUserEdits

internal data class AnimeDetailsState(
    val display: SAnime,
    val saved: Anime? = null,
    val refreshing: Boolean = true,
    val refreshError: ErrorCopy? = null,
) {
    val episodeDisplay get() = AnimeEpisodeDisplay.fromFlags(saved?.episodeFlags ?: 0L)
}

internal class AnimeDetailsScreenModel(
    private val entry: RegisteredAnimeSource,
    private val initial: SAnime,
    private val library: AnimeLibraryStore,
    private val scope: CoroutineScope,
    /** The stored row when the opener already has it (Library): the episodes start loading on the first frame. */
    initialSaved: Anime? = null,
    private val defaults: AnimeEpisodeDefaults = AnimeEpisodeDefaults(library),
) {
    private val mutableState = MutableStateFlow(AnimeDetailsState(initial, saved = initialSaved))
    val state = mutableState.asStateFlow()
    private var refreshJob: Job? = null
    private var defaultsApplied = false

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = scope.launch {
            mutableState.update { it.copy(refreshing = true, refreshError = null) }
            try {
                val cached = withContext(Dispatchers.IO) { library.getAnime(entry.source.id, initial.url) }
                    ?.let { withDefaultDisplay(it) }
                val show = cached?.toSourceAnime() ?: initial
                mutableState.update { it.copy(display = show, saved = cached) }
                val saved = withContext(Dispatchers.IO) {
                    refreshAndDownloadNew(library, cached, entry.source.name) {
                        checkNotNull(library.refresh(entry, show, fetchDetails = true))
                    }
                }
                val shown = withDefaultDisplay(saved)
                mutableState.update { it.copy(display = shown.toSourceAnime(), saved = shown) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AnimeLog.w("Could not refresh anime details", e)
                mutableState.update { it.copy(refreshError = errorCopyForUi(e)) }
            } finally {
                mutableState.update { it.copy(refreshing = false) }
            }
        }
    }

    suspend fun setFavorite(favorite: Boolean, shelves: Set<Long>) {
        // The stored row when there is one: the first frame may show the Library's entry with the user's edits.
        val display = state.value.display
        val applyDefaults = favorite && !defaultsApplied
        val shown = withContext(Dispatchers.IO) {
            val stored = library.getAnime(entry.source.id, display.url)
            val show = stored?.toSourceAnime() ?: display
            val id = library.setFavorite(entry.source.id, show, favorite, shelves)
            val saved = library.getAnime(id)
            if (applyDefaults && saved != null && stored?.favorite != true) defaults.applyTo(saved) else saved
        }
        if (favorite) defaultsApplied = true
        mutableState.update { it.copy(saved = shown) }
    }

    /** As book details do: a show outside the library starts with the default episode display, once per visit. */
    private suspend fun withDefaultDisplay(saved: Anime): Anime {
        if (defaultsApplied) return saved
        defaultsApplied = true
        return if (saved.favorite) saved else defaults.applyTo(saved)
    }

    /** Saves this show's display as the one new shows start with, and gives it to every library show if asked. */
    suspend fun setDefaultEpisodeDisplay(applyToLibrary: Boolean) {
        val display = state.value.episodeDisplay
        if (applyToLibrary) defaults.applyToLibrary(display)
        withContext(Dispatchers.IO) { defaults.display = display }
    }

    suspend fun resetEpisodeDisplay() {
        val id = state.value.saved?.id ?: return
        withContext(Dispatchers.IO) { library.setEpisodeDisplay(id, defaults.display) }
        reloadSaved()
    }

    suspend fun setEpisodeDisplay(display: AnimeEpisodeDisplay, excludedGroups: Set<String>) {
        val id = state.value.saved?.id ?: return
        withContext(Dispatchers.IO) { library.setEpisodeDisplay(id, display, excludedGroups) }
        reloadSaved()
    }

    suspend fun setUserEdits(edits: AnimeUserEdits?) {
        val id = state.value.saved?.id ?: return
        withContext(Dispatchers.IO) { library.setUserEdits(id, edits) }
        reloadSaved()
    }

    suspend fun reloadSaved() {
        val url = state.value.display.url
        val saved = withContext(Dispatchers.IO) { library.getAnime(entry.source.id, url) }
        mutableState.update { it.copy(saved = saved) }
    }
}
