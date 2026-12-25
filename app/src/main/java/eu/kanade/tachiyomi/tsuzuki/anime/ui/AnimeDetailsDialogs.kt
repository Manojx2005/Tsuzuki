package eu.kanade.tachiyomi.tsuzuki.anime.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.tsuzuki.anime.AnimeTrackingSheet
import eu.kanade.presentation.tsuzuki.components.errorHeading
import eu.kanade.presentation.tsuzuki.details.TsuzukiEditAnimeDialog
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodes
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeVideoChoice
import eu.kanade.tachiyomi.tsuzuki.anime.episodesBeforeLastWatched
import eu.kanade.tachiyomi.tsuzuki.anime.filterAnimeGroups
import eu.kanade.tachiyomi.tsuzuki.error.ErrorCopy
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.domain.category.anime.model.AnimeCategory
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
internal fun AnimeDetailsRemoveAndTrackingDialogs(
    title: String,
    saved: Anime?,
    favorite: Anime?,
    removingState: MutableState<Boolean>,
    trackingState: MutableState<Boolean>,
    removeFromLibrary: (Long) -> Unit,
) {
    var removing by removingState
    var showTracking by trackingState
    if (removing && favorite != null) {
        AnimeRemoveDialog(title, onDismiss = { removing = false }) { removeFromLibrary(favorite.id) }
    }
    if (showTracking && saved != null) {
        AnimeTrackingSheet(saved, onDismiss = { showTracking = false })
    }
}

@Composable
internal fun AnimeDetailsLibraryDialogs(
    context: Context,
    entry: RegisteredAnimeSource,
    shown: SAnime,
    saved: Anime?,
    coverUrl: String?,
    notes: String,
    shelves: List<AnimeCategory>,
    ui: AnimeDetailsUiState,
    duplicate: AnimeDuplicateMatch?,
    dismissDuplicate: () -> Unit,
    shelfSelectionState: MutableState<LongArray?>,
    coverState: MutableState<Boolean>,
    editingNotesState: MutableState<Boolean>,
    notesSaveErrorState: MutableState<ErrorCopy?>,
    editingInfoState: MutableState<Boolean>,
    library: AnimeLibraryStore,
    model: AnimeDetailsScreenModel,
    mutate: (suspend () -> Unit) -> Unit,
    mutateNotes: ((ErrorCopy) -> Unit, suspend () -> Unit) -> Unit,
    addToDefaultShelfOrAsk: suspend (Long) -> Unit,
    addToShelves: suspend (Set<Long>) -> Unit,
    openDetails: (Long) -> Unit,
    migrate: (Long, Long) -> Unit,
) {
    var shelfSelection by shelfSelectionState
    var showCover by coverState
    var editingNotes by editingNotesState
    var notesSaveError by notesSaveErrorState
    var editingInfo by editingInfoState
    duplicate?.let { match ->
        AnimeDuplicateDialog(
            existing = match.existing,
            adding = match.adding,
            addingSource = entry.source,
            onDismiss = dismissDuplicate,
            onAdd = {
                dismissDuplicate()
                mutate { addToDefaultShelfOrAsk(match.adding.id) }
            },
            onOpen = {
                dismissDuplicate()
                openDetails(match.existing.id)
            },
            onMigrate = {
                migrate(match.existing.id, match.adding.id)
            },
        )
    }
    shelfSelection?.let { initial ->
        AnimeShelfPicker(shelves, initial.toSet(), onDismiss = { shelfSelection = null }) { selectedShelves ->
            shelfSelection = null
            mutate { addToShelves(selectedShelves) }
        }
    }
    coverUrl?.takeIf { showCover && it.isNotBlank() }?.let { url ->
        val animeId = saved?.id?.takeIf { url != shown.thumbnail_url }
        val reset: (() -> Unit)? = animeId?.let { id ->
            {
                showCover = false
                mutate { withContext(Dispatchers.IO) { AnimeCustomCover.clear(context, id) } }
            }
        }
        AnimeCoverDialog(entry.source, shown.title, url, onReset = reset) { showCover = false }
    }
    if (editingNotes && saved != null) {
        AnimeNotesDialog(
            initial = notes,
            saving = ui.saving,
            saveError = notesSaveError?.let(context::errorHeading),
            onDismiss = {
                notesSaveError = null
                editingNotes = false
            },
        ) { text ->
            notesSaveError = null
            mutateNotes({ notesSaveError = it }) {
                withContext(Dispatchers.IO) { library.setNotes(saved.id, text) }
                editingNotes = false
            }
        }
    }
    if (editingInfo && saved != null) {
        TsuzukiEditAnimeDialog(
            anime = saved,
            onDismissRequest = { editingInfo = false },
            onSave = { edits -> mutate { model.setUserEdits(edits) } },
        )
    }
}

@Composable
internal fun AnimeDetailsEpisodeSheets(
    context: Context,
    ui: AnimeDetailsUiState,
    entry: RegisteredAnimeSource,
    display: SAnime,
    shown: SAnime,
    saved: Anime?,
    details: AnimeDetailsState,
    episodeState: AnimeEpisodes,
    excludedGroups: Set<String>,
    filtered: List<Episode>,
    ordered: () -> List<Episode>,
    downloadStatuses: Map<Long, AnimeDownloadStatus>,
    downloads: AnimeDownloads,
    saveState: MutableState<Boolean>,
    relatedState: MutableState<Boolean>,
    defaultsState: MutableState<Boolean>,
    library: AnimeLibraryStore,
    model: AnimeDetailsScreenModel,
    enqueue: (List<Episode>) -> Unit,
    playExternally: (String, Episode, Video) -> Unit,
    openDetails: (Long) -> Unit,
    mutate: (suspend () -> Unit) -> Unit,
    syncWatchedProgress: suspend (List<Episode>) -> Unit,
) {
    var showSave by saveState
    var showRelated by relatedState
    var showDefaults by defaultsState
    if (showSave) {
        AnimeSaveSheet(
            ordered = ordered(),
            statuses = downloadStatuses,
            onDismiss = { showSave = false },
            onChoose = {
                ui.selection = filtered.filter {
                    val status = downloadStatuses[it.id]
                    status == null || status == AnimeDownloadStatus.Failed
                }.map(Episode::id).toLongArray()
            },
            onSave = { enqueue(it) },
        )
    }
    ui.optionsForId?.let { id -> episodeState.items.firstOrNull { it.id == id } }?.let { episode ->
        val status = downloadStatuses[episode.id]
        AnimeEpisodeOptionsSheet(
            entry = entry,
            episode = episode,
            onDismiss = { ui.optionsForId = null },
            onPlay = { video ->
                val track = !Injekt.get<BasePreferences>().incognitoMode.get()
                AnimePlayback.launchEpisode(context, episode.id, track, selectedVideo = video)
            },
            onPlayExternally = { video -> playExternally(shown.title, episode, video) },
            onDownload = { choice: AnimeVideoChoice ->
                downloads.enqueue(entry.source.id, entry.source.name, shown.title, listOf(episode), choice)
            }.takeIf { status == null || status == AnimeDownloadStatus.Failed },
        )
    }
    if (showRelated) {
        AnimeRelatedSheet(entry, display, library, onDismiss = { showRelated = false }) { show ->
            mutate { openDetails(withContext(Dispatchers.IO) { library.cacheSearchResult(entry.source.id, show) }) }
        }
    }
    if (showDefaults) {
        AnimeEpisodeDefaultsDialog(onDismiss = { showDefaults = false }) { applyToLibrary ->
            mutate {
                model.setDefaultEpisodeDisplay(applyToLibrary)
                context.toast(context.getString(R.string.tsz_anime_more_defaults_updated))
            }
        }
    }
    if (ui.showFilter) {
        AnimeEpisodeFilterSheet(
            display = details.episodeDisplay,
            groups = episodeState.groups,
            excludedGroups = excludedGroups,
            onDismiss = { ui.showFilter = false },
            // Same episodes the store marks: excluded subtitle groups are skipped.
            canMarkUntilLastWatched = saved != null && !ui.saving &&
                episodesBeforeLastWatched(ordered().filterAnimeGroups(excludedGroups)).isNotEmpty(),
            onMarkUntilLastWatched = {
                if (saved != null) {
                    ui.showFilter = false
                    mutate {
                        val changed = withContext(Dispatchers.IO) { library.markUntilLastWatched(saved.id) }
                        syncWatchedProgress(changed)
                    }
                }
            },
            onSetAsDefault = { showDefaults = true },
            onReset = { mutate { model.resetEpisodeDisplay() } },
        ) { displayOptions, groups ->
            // Applies at once and stays open, as the book chapter dialog does.
            mutate { model.setEpisodeDisplay(displayOptions, groups) }
        }
    }
}

internal data class AnimeDuplicateMatch(val existing: Anime, val adding: Anime)
