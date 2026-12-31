package eu.kanade.tachiyomi.tsuzuki.anime.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.components.InLibraryBadge
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.library.components.CommonMangaItemDefaults
import eu.kanade.presentation.library.components.MangaComfortableGridItem
import eu.kanade.presentation.library.components.MangaCompactGridItem
import eu.kanade.presentation.library.components.MangaListItem
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.anime.openAnime
import eu.kanade.presentation.tsuzuki.components.errorHeading
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.defaultAnimeShelves
import eu.kanade.tachiyomi.tsuzuki.error.errorCopyForUi
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Grid cells of the book catalogue: the number set for the library, or as many as fit when it is 0. */
internal fun animeCatalogueColumns(mode: LibraryDisplayMode, columns: Int = 0): GridCells = when {
    mode == LibraryDisplayMode.List -> GridCells.Fixed(1)
    columns == 0 -> GridCells.Adaptive(128.dp)
    else -> GridCells.Fixed(columns)
}

/** Saved title IDs by URL, for the library badge and migration entry. */
@Composable
internal fun rememberAnimeCatalogueLibrary(store: AnimeLibraryStore, sourceId: Long): State<Map<String, Long>> =
    remember(store, sourceId) {
        store.observeLibrary().map { entries ->
            entries.asSequence().map { it.anime }.filter { it.source == sourceId }.associate { it.url to it.id }
        }
    }.collectAsState(emptyMap())

internal fun catalogueMigrationId(savedId: Long?, sourceId: Long, availableSourceIds: Set<Long>): Long? =
    savedId?.takeIf { availableSourceIds.any { target -> target != sourceId } }

/** A title drawn by the book catalogue's items, so both look and dim alike. */
@Composable
internal fun AnimeCatalogueItem(
    source: AnimeSource,
    anime: SAnime,
    mode: LibraryDisplayMode,
    inLibrary: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val coverAlpha = if (inLibrary) CommonMangaItemDefaults.BrowseFavoriteCoverAlpha else 1f
    when (mode) {
        LibraryDisplayMode.List -> MangaListItem(
            title = anime.title,
            onClick = onClick,
            onLongClick = onLongClick,
            badge = { InLibraryBadge(enabled = inLibrary) },
            coverAlpha = coverAlpha,
            cover = {
                MangaCover.Square(
                    rememberAnimeImage(source, anime.thumbnail_url),
                    modifier = it,
                    generatedTitle = anime.title,
                )
            },
            sidePadding = 8.dp,
        )
        LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> MangaCompactGridItem(
            coverData = null,
            title = anime.title.takeIf { mode == LibraryDisplayMode.CompactGrid },
            onClick = onClick,
            onLongClick = onLongClick,
            coverAlpha = coverAlpha,
            coverBadgeStart = { InLibraryBadge(enabled = inLibrary) },
            cover = { AnimeCover(source, anime, it) },
        )
        LibraryDisplayMode.ComfortableGrid -> MangaComfortableGridItem(
            coverData = null,
            title = anime.title,
            onClick = onClick,
            onLongClick = onLongClick,
            coverAlpha = coverAlpha,
            coverBadgeStart = { InLibraryBadge(enabled = inLibrary) },
            cover = { AnimeCover(source, anime, it) },
        )
    }
}

/** The book catalogue's display menu: comfortable grid, compact grid, list, cover-only grid. */
@Composable
internal fun AnimeCatalogueDisplayMenu(
    expanded: Boolean,
    current: LibraryDisplayMode,
    onDismiss: () -> Unit,
    onSelect: (LibraryDisplayMode) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        listOf(
            LibraryDisplayMode.ComfortableGrid to MR.strings.action_display_comfortable_grid,
            LibraryDisplayMode.CompactGrid to MR.strings.action_display_grid,
            LibraryDisplayMode.List to MR.strings.action_display_list,
            LibraryDisplayMode.CoverOnlyGrid to MR.strings.action_display_cover_only_grid,
        ).forEach { (mode, label) ->
            DropdownMenuItem(
                text = { Text(tsuzukiMenuLabel(stringResource(label))) },
                trailingIcon = if (mode == current) {
                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                } else {
                    null
                },
                onClick = {
                    onDismiss()
                    onSelect(mode)
                },
            )
        }
    }
}

/**
 * Long-press on a catalogue result (AP10): adds it to the library through the duplicate check and the shelf
 * picker, or, when it is already saved, asks before removing it. Same steps as the details screen's button.
 */
internal class AnimeCatalogueLongPress {
    var duplicate by mutableStateOf<Pair<Anime, Anime>?>(null)
    var shelves by mutableStateOf<Pair<Long, Set<Long>>?>(null)
    var removing by mutableStateOf<Anime?>(null)
}

@Composable
internal fun rememberAnimeCatalogueLongPress(
    source: AnimeSource,
    store: AnimeLibraryStore,
): Pair<AnimeCatalogueLongPress, (SAnime) -> Unit> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { AnimeCatalogueLongPress() }
    val onLongPress: (SAnime) -> Unit = { anime ->
        scope.launch {
            runCatalogueAction(context) {
                val adding = withContext(Dispatchers.IO) {
                    val id = store.cacheSearchResult(source.id, anime)
                    checkNotNull(store.getAnime(id))
                }
                if (adding.favorite) {
                    state.removing = adding
                    return@runCatalogueAction
                }
                val existing = store.findDuplicate(adding)
                if (existing == null) {
                    addToDefaultShelfOrAsk(state, store, adding.id)
                } else {
                    state.duplicate = existing to adding
                }
            }
        }
    }
    return state to onLongPress
}

@Composable
internal fun AnimeCatalogueLongPressDialogs(
    state: AnimeCatalogueLongPress,
    source: AnimeSource,
    store: AnimeLibraryStore,
    savedByUrl: Map<String, Long>,
    availableSourceIds: Set<Long>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shelves by remember(store) { store.observeShelves() }.collectAsState(emptyList())
    state.duplicate?.let { (existing, adding) ->
        AnimeDuplicateDialog(
            existing = existing,
            adding = adding,
            addingSource = source,
            onDismiss = { state.duplicate = null },
            onAdd = {
                state.duplicate = null
                scope.launch {
                    runCatalogueAction(context) { addToDefaultShelfOrAsk(state, store, adding.id) }
                }
            },
            onOpen = {
                state.duplicate = null
                openAnime(context, existing.id)
            },
            onMigrate = {
                state.duplicate = null
                context.startActivity(AnimeMigrationActivity.fromAnime(context, existing.id, adding.id))
            },
        )
    }
    state.shelves?.let { (id, initial) ->
        key(id) {
            AnimeShelfPicker(shelves, initial, onDismiss = { state.shelves = null }) { selected ->
                state.shelves = null
                scope.launch {
                    runCatalogueAction(context) { addToShelves(store, id, selected) }
                }
            }
        }
    }
    state.removing?.let { anime ->
        val migrationId = catalogueMigrationId(savedByUrl[anime.url], source.id, availableSourceIds)
        AlertDialog(
            onDismissRequest = { state.removing = null },
            title = { Text(tsuzukiMenuLabel(anime.title)) },
            text = {
                Column {
                    Text(stringResource(MR.strings.remove_manga, anime.title))
                    if (migrationId != null) {
                        TextButton(onClick = {
                            state.removing = null
                            scope.launch {
                                runCatalogueAction(context) {
                                    if (withContext(Dispatchers.IO) { store.getAnime(migrationId)?.favorite } == true) {
                                        context.startActivity(AnimeMigrationActivity.fromAnime(context, migrationId))
                                    }
                                }
                            }
                        }) { Text(tsuzukiMenuLabel(stringResource(MR.strings.action_migrate))) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    state.removing = null
                    scope.launch {
                        runCatalogueAction(context) {
                            withContext(Dispatchers.IO) { store.setCachedFavorite(anime.id, favorite = false) }
                        }
                    }
                }) { Text(stringResource(MR.strings.action_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { state.removing = null }) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}

/** Adds the show to the default shelf, or opens the shelf picker when there is none, as adding a book does. */
private suspend fun addToDefaultShelfOrAsk(state: AnimeCatalogueLongPress, store: AnimeLibraryStore, id: Long) {
    val (shelves, initial) = withContext(Dispatchers.IO) {
        val preferred = defaultAnimeShelves(store)
        preferred to if (preferred == null) store.shelfIds(id) else emptySet()
    }
    if (shelves == null) state.shelves = id to initial else addToShelves(store, id, shelves)
}

private suspend fun addToShelves(store: AnimeLibraryStore, id: Long, shelves: Set<Long>) =
    withContext(Dispatchers.IO) {
        store.getAnime(id)?.takeUnless { it.favorite }?.let { AnimeEpisodeDefaults(store).applyTo(it) }
        store.setCachedFavorite(id, favorite = true, shelfIds = shelves)
    }

private suspend fun runCatalogueAction(context: Context, block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AnimeLog.w("Anime catalogue library action failed", e)
        context.toast(context.errorHeading(errorCopyForUi(e)))
    }
}
