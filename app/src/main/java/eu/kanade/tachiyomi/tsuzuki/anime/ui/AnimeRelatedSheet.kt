package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiAdaptiveSheet
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.browse.TsuzukiInLibraryBadge
import eu.kanade.presentation.tsuzuki.components.errorHeading
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeStreamException
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.callAnimeSource
import eu.kanade.tachiyomi.tsuzuki.error.errorCopyForUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource as mokoStringResource

/** Shows under one heading of the source's related list. */
internal data class AnimeRelatedGroup(val name: String, val shows: List<SAnime>)

/** Sources can list related shows since extensions-lib 17; older ones don't have the property at all. */
internal fun RegisteredAnimeSource.offersRelatedShows(): Boolean = libVersion >= RELATED_LIB_VERSION &&
    try {
        source.supportsRelatedAnime
    } catch (e: LinkageError) {
        AnimeLog.w("${source.name} can't say whether it lists related shows", e)
        false
    }

/** Leaves out the show itself, repeats and headings with nothing under them. */
internal fun relatedGroups(groups: List<AnimeRelatedGroup>, ownUrl: String): List<AnimeRelatedGroup> =
    groups.map { group -> group.copy(shows = group.shows.filter { it.url != ownUrl }.distinctBy { it.url }) }
        .filter { it.shows.isNotEmpty() }

/** The source's related shows, asked for when the sheet opens. [onOpen] gets the tapped one. */
@Composable
internal fun AnimeRelatedSheet(
    entry: RegisteredAnimeSource,
    anime: SAnime,
    library: AnimeLibraryStore,
    onDismiss: () -> Unit,
    onOpen: (SAnime) -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    val context = LocalContext.current
    val saved by rememberAnimeCatalogueLibrary(library, entry.source.id)
    var attempt by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<Result<List<AnimeRelatedGroup>>?>(null) }
    LaunchedEffect(entry, anime.url, attempt) {
        result = null
        result = try {
            withContext(Dispatchers.IO) {
                val groups = withTimeoutOrNull(RELATED_TIMEOUT_MS) {
                    callAnimeSource { entry.source.getRelatedAnimeList(anime) }
                } ?: throw AnimeStreamException("The source did not respond within 20 s")
                Result.success(relatedGroups(groups.map { AnimeRelatedGroup(it.name, it.animes) }, anime.url))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnimeLog.w("Could not load related shows", e)
            Result.failure(e)
        }
    }
    TsuzukiAdaptiveSheet(onDismissRequest = onDismiss) { close ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 680.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
        ) {
            item {
                Text(
                    text = tsuzukiMenuLabel(stringResource(R.string.tsz_anime_more_related)),
                    modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.dotOn,
                )
            }
            val groups = result?.getOrNull()
            val failure = result?.exceptionOrNull()
            when {
                failure != null -> item {
                    AnimeCatalogueStatus(context.errorHeading(errorCopyForUi(failure))) { attempt++ }
                }
                groups == null -> item {
                    Text(
                        text = tsuzukiMenuLabel(stringResource(R.string.tsz_anime_player_server_loading)),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.mutedText,
                    )
                }
                groups.isEmpty() -> item {
                    Text(
                        text = tsuzukiMenuLabel(mokoStringResource(MR.strings.no_results_found)),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.mutedText,
                    )
                }
                else -> items(groups) { group ->
                    if (group.name.isNotBlank()) TsuzukiSectionLabel(group.name)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(group.shows, key = { it.url }) { show ->
                            Column(
                                Modifier.width(96.dp).tsuzukiClickable(role = Role.Button) {
                                    close {
                                        onOpen(show)
                                        onDismiss()
                                    }
                                },
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box {
                                    AnimeCover(entry.source, show, Modifier.fillMaxWidth())
                                    if (show.url in saved) {
                                        Box(Modifier.align(Alignment.TopStart).padding(4.dp)) {
                                            TsuzukiInLibraryBadge()
                                        }
                                    }
                                }
                                Text(
                                    text = tsuzukiMenuLabel(show.title),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.dotOn,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val RELATED_LIB_VERSION = 17.0
private const val RELATED_TIMEOUT_MS = 20_000L
