package eu.kanade.presentation.tsuzuki.anime

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.outlined.SwapCalls
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.manga.DownloadAction
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.selection.SelectionAction
import eu.kanade.presentation.tsuzuki.selection.TsuzukiSelectionBar
import eu.kanade.presentation.tsuzuki.selection.awaitTsuzukiUndo
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager
import eu.kanade.tachiyomi.tsuzuki.anime.animeEpisodeNumberOrder
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadEntry
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import eu.kanade.tachiyomi.tsuzuki.anime.excludedAnimeGroups
import eu.kanade.tachiyomi.tsuzuki.anime.filterAnimeGroups
import eu.kanade.tachiyomi.tsuzuki.anime.toSourceAnime
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTrackProgressJob
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeMigrationActivity
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeShelfPicker
import eu.kanade.tachiyomi.ui.library.LibraryViewModel
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.domain.category.anime.model.AnimeCategory
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.ui.res.stringResource as androidStringResource
import tachiyomi.core.common.i18n.stringResource as contextStringResource

internal enum class AnimeLibraryDownload(val count: Int?, val bookAction: DownloadAction?) {
    NextOne(1, DownloadAction.NEXT_1_CHAPTER),
    NextFive(5, DownloadAction.NEXT_5_CHAPTERS),
    NextTen(10, DownloadAction.NEXT_10_CHAPTERS),
    Unwatched(null, DownloadAction.UNREAD_CHAPTERS),
    All(null, null),
}

internal fun episodesToDownload(
    episodes: List<Episode>,
    choice: AnimeLibraryDownload,
    unavailable: Set<Long>,
): List<Episode> {
    val eligible = episodes.asSequence()
        .filter { it.id !in unavailable && (choice == AnimeLibraryDownload.All || !it.seen) }
        .sortedWith(animeEpisodeNumberOrder)
    return (choice.count?.let(eligible::take) ?: eligible).toList()
}

internal data class BookLibrarySelection(
    val model: LibraryViewModel,
    val entries: List<Manga>,
    val downloadable: Boolean,
)

/** Library actions and the Undo prompt survive switches between Home tabs. */
internal class AnimeLibraryActionModel : ViewModel() {
    val snackbar = SnackbarHostState()
}

/**
 * Mark watched / unwatched for a mixed selection. Anime first, from a snapshot: if the book write then fails,
 * [revertAnime] puts the episodes back exactly (watched state and position) and nothing is left half applied. (Undoing
 * the books instead would mark every chapter unread and lose their earlier progress.)
 */
internal suspend fun <T> markLibrarySeen(
    seen: Boolean,
    setAnime: suspend (Boolean) -> List<T>,
    revertAnime: suspend () -> Unit,
    setBooks: (suspend (Boolean) -> Unit)?,
): List<T> = withNonCancellableContext {
    val changed = setAnime(seen)
    try {
        setBooks?.invoke(seen)
    } catch (error: Exception) {
        try {
            revertAnime()
        } catch (rollbackError: Exception) {
            if (rollbackError !== error) error.addSuppressed(rollbackError)
        }
        throw error
    }
    changed
}

internal suspend fun changeLibraryFavorites(
    favorite: Boolean,
    setBooks: (suspend (Boolean) -> Boolean)?,
    setAnime: suspend (Boolean) -> Unit,
) = withNonCancellableContext {
    check(setBooks?.invoke(favorite) != false)
    try {
        setAnime(favorite)
    } catch (error: Exception) {
        try {
            check(setBooks?.invoke(!favorite) != false)
        } catch (rollbackError: Exception) {
            if (rollbackError !== error) error.addSuppressed(rollbackError)
        }
        throw error
    }
}

/** The saved downloads of [animeIds], the ones "delete downloaded" removes. */
internal fun animeDownloadsToDelete(entries: List<AnimeDownloadEntry>, animeIds: Set<Long>): List<Long> =
    entries.filter { it.animeId in animeIds && it.status == AnimeDownloadStatus.Saved }.map { it.episodeId }

/**
 * Remove and More › Delete. Downloads go at once (as in the book dialog); leaving the library offers Undo, which puts
 * the entries back in the library only.
 */
internal suspend fun removeLibrarySelection(
    removeFromLibrary: Boolean,
    deleteDownloads: Boolean,
    setFavorites: suspend (Boolean) -> Unit,
    deleteSavedDownloads: () -> Unit,
    awaitUndo: suspend () -> Boolean,
) {
    if (removeFromLibrary) setFavorites(false)
    if (deleteDownloads) deleteSavedDownloads()
    if (removeFromLibrary && awaitUndo()) setFavorites(true)
}

/** Sends the furthest newly watched episode of each show to its trackers; nothing in incognito. */
private suspend fun syncTrackers(context: Context, watched: List<Episode>) {
    if (Injekt.get<BasePreferences>().incognitoMode.get()) return
    watched.filter { it.episodeNumber.isFinite() }.groupBy(Episode::animeId).values.forEach { episodes ->
        episodes.maxByOrNull(Episode::episodeNumber)?.let { AnimeTrackProgressJob.enqueue(context, it) }
    }
}

/** The show's page on its site; null when it has none (a local folder, or a source that is not installed). */
internal fun animeLink(anime: Anime, source: AnimeSource?): String? = runCatching {
    val url = (source as? AnimeHttpSource)?.getAnimeUrl(anime.toSourceAnime()) ?: anime.url
    url.toHttpUrlOrNull()?.toString()
}.getOrNull()

internal class AnimeLibraryActions {
    var picker by mutableStateOf<ShelfSelection?>(null)
    var removeConfirmation by mutableStateOf<RemoveSelection?>(null)

    data class RemoveSelection(
        val downloadsLabel: Int?,
        val onConfirm: (removeFromLibrary: Boolean, deleteDownloads: Boolean) -> Unit,
    )

    data class ShelfSelection(
        val shelves: List<AnimeCategory>,
        val initial: Set<Long>,
        val onSave: (Set<Long>) -> Unit,
    )
}

@Composable
internal fun AnimeLibraryActionDialogs(actions: AnimeLibraryActions) {
    actions.picker?.let { picker ->
        key(picker) {
            AnimeShelfPicker(picker.shelves, picker.initial, onDismiss = { actions.picker = null }) {
                actions.picker = null
                picker.onSave(it)
            }
        }
    }
    actions.removeConfirmation?.let { remove ->
        AnimeRemoveLibraryDialog(
            downloadsLabel = remove.downloadsLabel,
            onDismissRequest = { actions.removeConfirmation = null },
            onConfirm = remove.onConfirm,
        )
    }
}

/** The book Library's remove dialog (DeleteLibraryMangaDialog) with the two choices that apply to anime. */
@Composable
private fun AnimeRemoveLibraryDialog(
    downloadsLabel: Int?,
    onDismissRequest: () -> Unit,
    onConfirm: (removeFromLibrary: Boolean, deleteDownloads: Boolean) -> Unit,
) {
    var removeFromLibrary by remember { mutableStateOf(false) }
    var deleteDownloads by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        dismissButton = {
            TextButton(onClick = onDismissRequest) { Text(stringResource(MR.strings.action_cancel)) }
        },
        confirmButton = {
            TextButton(
                enabled = removeFromLibrary || deleteDownloads,
                onClick = {
                    onDismissRequest()
                    onConfirm(removeFromLibrary, deleteDownloads && downloadsLabel != null)
                },
            ) { Text(stringResource(MR.strings.action_ok)) }
        },
        title = { Text(stringResource(MR.strings.action_remove)) },
        text = {
            Column {
                LabeledCheckbox(
                    label = stringResource(MR.strings.manga_from_library),
                    checked = removeFromLibrary,
                    onCheckedChange = { removeFromLibrary = it },
                )
                if (downloadsLabel != null) {
                    LabeledCheckbox(
                        label = androidStringResource(downloadsLabel),
                        checked = deleteDownloads,
                        onCheckedChange = { deleteDownloads = it },
                    )
                }
            }
        },
    )
}

@Composable
internal fun AnimeLibraryActionBar(
    selected: List<Anime>,
    actions: AnimeLibraryActions,
    actionModel: AnimeLibraryActionModel,
    snackbar: SnackbarHostState,
    clear: () -> Unit,
    books: BookLibrarySelection? = null,
) {
    val context = LocalContext.current
    val application = context.applicationContext
    val dialogScope = rememberCoroutineScope()
    val library = remember { Injekt.get<AnimeLibraryStore>() }
    val downloads = remember { Injekt.get<AnimeDownloads>() }
    val ids = selected.mapTo(linkedSetOf(), Anime::id)
    val markLabel = if (books == null) R.string.tsz_anime_mark_seen else R.string.tsz_library_mark_finished
    val unmarkLabel = if (books == null) R.string.tsz_anime_mark_unseen else R.string.tsz_library_mark_unfinished

    fun launchAction(scope: CoroutineScope = actionModel.viewModelScope, action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AnimeLog.w("Anime library selection action failed", error)
                snackbar.showSnackbar(application.contextStringResource(MR.strings.internal_error))
            }
        }
    }

    fun mark(seen: Boolean) {
        clear()
        launchAction {
            val pending = if (seen) markLabel else unmarkLabel
            if (snackbar.awaitTsuzukiUndo(application, application.getString(pending))) return@launchAction
            val episodeIds = buildSet {
                for (entry in selected) {
                    library.getEpisodes(entry.id).filterAnimeGroups(entry.memo.excludedAnimeGroups())
                        .mapTo(this, Episode::id)
                }
            }
            val before = library.episodeProgress(episodeIds)
            val changed = markLibrarySeen(
                seen = seen,
                setAnime = { library.setEpisodesSeen(episodeIds, it) },
                revertAnime = { library.restoreEpisodeProgress(before) },
                setBooks = books?.let { { value: Boolean -> it.model.applyReadSelection(it.entries, value) } },
            )
            if (seen) syncTrackers(application, changed)
        }
    }

    fun markUntilLastWatched() {
        clear()
        launchAction {
            val pending = application.getString(R.string.tsz_anime_mark_until_last_watched)
            if (snackbar.awaitTsuzukiUndo(application, pending)) return@launchAction
            selected.forEach { syncTrackers(application, library.markUntilLastWatched(it.id)) }
        }
    }

    fun copyLinks() {
        val bookLinks = books?.model?.getSelectedMangaUrls().orEmpty()
        clear()
        launchAction {
            val sources = Injekt.get<AnimeSourceManager>().ensureLoaded().associate { it.source.id to it.source }
            val links = withContext(Dispatchers.IO) {
                selected.mapNotNull { animeLink(it, sources[it.source]) }
            } + bookLinks
            if (links.isNotEmpty()) {
                val label = application.contextStringResource(TDMR.strings.action_copy_links)
                context.copyToClipboard(label, links.joinToString("\n"))
            }
        }
    }

    fun download(choice: AnimeLibraryDownload) {
        choice.bookAction?.let { books?.model?.performDownloadAction(it) }
        clear()
        launchAction {
            val manager = Injekt.get<AnimeSourceManager>()
            val sources = manager.ensureLoaded().associateBy { it.source.id }
            for (entry in selected) {
                val source = sources[entry.source]?.source ?: continue
                val unavailable = downloads.state.value.entries.asSequence()
                    .filter { it.animeId == entry.id && it.status != AnimeDownloadStatus.Failed }
                    .mapTo(hashSetOf()) { it.episodeId }
                val available = library.getEpisodes(entry.id).filterAnimeGroups(entry.memo.excludedAnimeGroups())
                val episodes = episodesToDownload(available, choice, unavailable)
                downloads.enqueue(entry.source, source.name, entry.title, episodes)
            }
            selected.firstOrNull { it.source !in sources }?.let {
                val name = manager.stub(it.source)?.name ?: it.source.toString()
                snackbar.showSnackbar(application.contextStringResource(MR.strings.source_not_installed, name))
            }
        }
    }

    fun deleteSavedDownloads() {
        books?.model?.removeMangas(books.entries, deleteFromLibrary = false, deleteChapters = true)
        animeDownloadsToDelete(downloads.state.value.entries, ids).forEach(downloads::remove)
    }

    fun remove(removeFromLibrary: Boolean, deleteDownloads: Boolean) {
        clear()
        launchAction {
            val setBooks: (suspend (Boolean) -> Boolean)? = books?.let {
                { favorite -> it.model.setLibraryFavorites(it.entries, favorite) }
            }
            removeLibrarySelection(
                removeFromLibrary = removeFromLibrary,
                deleteDownloads = deleteDownloads,
                setFavorites = { favorite ->
                    changeLibraryFavorites(favorite, setBooks) { library.setLibraryFavorites(ids, it) }
                },
                deleteSavedDownloads = { deleteSavedDownloads() },
                awaitUndo = {
                    val message = application.contextStringResource(MR.strings.manga_removed_library)
                    snackbar.awaitTsuzukiUndo(application, message)
                },
            )
        }
    }

    val primary = listOfNotNull(
        if (books == null) {
            SelectionAction(
                title = stringResource(MR.strings.action_move_category),
                icon = Icons.AutoMirrored.Outlined.Label,
                shortTitle = stringResource(MR.strings.tsz_q9_shelf),
                onClick = {
                    launchAction(dialogScope) {
                        val shared = selected.map<Anime, Set<Long>> { library.shelfIds(it.id) }.reduce { left, right ->
                            left intersect
                                right
                        }
                        actions.picker = AnimeLibraryActions.ShelfSelection(library.getShelves(), shared) { shelves ->
                            clear()
                            launchAction { library.moveLibraryAnime(ids, shelves) }
                        }
                    }
                },
            )
        } else {
            null
        },
        SelectionAction(
            androidStringResource(markLabel),
            Icons.Outlined.DoneAll,
            { mark(true) },
            shortTitle = androidStringResource(
                if (books == null) R.string.tsz_anime_mark_watched_short else R.string.tsz_library_mark_finished,
            ),
        ),
        if (books?.downloadable != false) {
            SelectionAction(
                title = stringResource(MR.strings.action_save),
                icon = Icons.Outlined.Download,
                menu = { expanded, dismiss ->
                    DropdownMenu(expanded = expanded, onDismissRequest = dismiss) {
                        AnimeLibraryDownload.entries.filter {
                            books == null || it.bookAction != null
                        }.forEach { choice ->
                            val title = when (choice) {
                                AnimeLibraryDownload.Unwatched -> androidStringResource(
                                    if (books == null) {
                                        R.string.tsz_anime_unwatched
                                    } else {
                                        R.string.tsz_selection_download_incomplete
                                    },
                                )
                                AnimeLibraryDownload.All -> stringResource(MR.strings.tsz_download_all)
                                else -> androidStringResource(
                                    R.string.tsz_selection_download_next,
                                    requireNotNull(choice.count),
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(tsuzukiMenuLabel(title)) },
                                onClick = {
                                    dismiss()
                                    download(choice)
                                },
                            )
                        }
                    }
                },
            )
        } else {
            null
        },
        // As in the book Library: at once, with Undo (board Q9Undo). Deleting downloads is under More › Delete.
        SelectionAction(
            stringResource(MR.strings.action_remove),
            Icons.Outlined.Delete,
            { remove(removeFromLibrary = true, deleteDownloads = false) },
        ),
    )
    // The book selection's order. Shelves and sources are kept per kind, so a mixed selection has no Shelf or Migrate.
    val additional = listOfNotNull(
        SelectionAction(
            androidStringResource(R.string.tsz_anime_mark_until_last_watched),
            ImageVector.vectorResource(R.drawable.ic_done_prev_24dp),
            { markUntilLastWatched() },
        ).takeIf { books == null },
        SelectionAction(androidStringResource(unmarkLabel), Icons.Outlined.RemoveDone, { mark(false) }),
        SelectionAction(stringResource(MR.strings.migrate), Icons.Outlined.SwapCalls, onClick = {
            clear()
            context.startActivity(AnimeMigrationActivity.fromSelection(context, ids))
        }).takeIf { books == null },
        SelectionAction(stringResource(MR.strings.action_delete), Icons.Outlined.Delete, onClick = {
            // Cancel keeps the selection.
            val downloadsLabel = when {
                books == null -> R.string.tsz_anime_downloaded_episodes
                books.downloadable -> R.string.tsz_library_downloaded_chapters_episodes
                else -> null
            }
            actions.removeConfirmation = AnimeLibraryActions.RemoveSelection(downloadsLabel, ::remove)
        }),
        SelectionAction(stringResource(TDMR.strings.action_copy_links), Icons.Outlined.MoreVert, { copyLinks() }),
    )
    TsuzukiSelectionBar(primary, additionalActions = additional)
}
