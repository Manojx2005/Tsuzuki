package eu.kanade.presentation.tsuzuki.browse

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.browse.components.EmptyResultItem
import eu.kanade.presentation.browse.components.InLibraryBadge
import eu.kanade.presentation.library.components.CommonMangaItemDefaults
import eu.kanade.presentation.library.components.MangaComfortableGridItem
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillRow
import eu.kanade.presentation.theme.tsuzuki.TsuzukiProgressBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.components.TsuzukiErrorState
import eu.kanade.presentation.tsuzuki.components.TsuzukiLoadingStages
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.source.tsuzuki.withSourceHealth
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeCover
import eu.kanade.tachiyomi.tsuzuki.search.BookSearchKind
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchStats
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchViewModel
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SourceFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

internal fun showAnimeGlobalSearch(enabled: Boolean, sourceCount: Int): Boolean = enabled && sourceCount > 0

internal fun selectAnimeSearchSources(
    available: List<RegisteredAnimeSource>,
    pinnedIds: Set<String>,
    pinnedOnly: Boolean,
): List<RegisteredAnimeSource> = available
    .filter { !pinnedOnly || it.source.id.toString() in pinnedIds }
    .sortedWith(compareBy({ it.source.id.toString() !in pinnedIds }, { it.source.name.lowercase() }, { it.source.id }))

internal data class AnimeSearchSourceResult(
    val entry: RegisteredAnimeSource,
    val titles: List<SAnime>? = null,
    val elapsedMillis: Long? = null,
    val failed: Boolean = false,
    val error: Throwable? = null,
) {
    val loading: Boolean get() = titles == null && !failed
}

/** Kept by the screen, so the results are still there after Back from a title. */
internal class AnimeGlobalSearch : ViewModel() {
    var selected by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
        private set
    var pinnedOnly by mutableStateOf(false)
    var hasResultsOnly by mutableStateOf(false)
    var revision by mutableIntStateOf(0)
        private set
    var results by mutableStateOf(emptyList<AnimeSearchSourceResult>())
        private set

    /** What [results] were searched with. */
    var asked by mutableStateOf("")
        private set

    /** The search [results] are complete for. */
    private var answered: Any? = null
    private var searches = 0

    val finished: Int get() = results.count { !it.loading }
    val resultCount: Int get() = results.sumOf { it.titles.orEmpty().size }

    /** The slowest source once all have answered; they are asked at the same time. */
    val elapsedMillis: Long?
        get() = if (finished < results.size) null else results.maxOfOrNull { it.elapsedMillis ?: 0 } ?: 0

    fun select(anime: Boolean, text: String?) {
        if (selected == anime) return
        selected = anime
        if (anime) submit(text.orEmpty())
    }

    fun submit(text: String) {
        query = text.trim()
        revision++
    }

    companion object {
        @Volatile private var animeFirst: String? = null

        /**
         * The next global search opens on the Anime pill (Browse › Anime toolbar, AP10) and, from anime details
         * (title, author or genre tap), searches [query] there at once.
         */
        fun openAnimeFirst(query: String = "") {
            animeFirst = query
        }

        /** The query the next global search should run on the Anime pill, or null when none was requested. */
        internal fun consumeAnimeFirst(): String? = animeFirst.also { animeFirst = null }
    }

    suspend fun search(sources: List<RegisteredAnimeSource>, submitted: String) = coroutineScope {
        val request = Triple(submitted, revision, sources.map { it.source.id })
        if (answered == request) return@coroutineScope
        answered = null
        searches++
        this@AnimeGlobalSearch.asked = submitted
        if (submitted.isBlank()) {
            results = emptyList()
            return@coroutineScope
        }
        results = sources.map { AnimeSearchSourceResult(it) }
        val permits = Semaphore(5)
        sources.mapIndexed { index, entry ->
            launch {
                val item = permits.withPermit { searchAnimeSource(entry, submitted) }
                ensureActive()
                results = results.toMutableList().apply { this[index] = item }
            }
        }.joinAll()
        answered = request
    }

    /** Asks one source again after it failed. */
    suspend fun retry(entry: RegisteredAnimeSource) {
        val current = searches
        put(AnimeSearchSourceResult(entry))
        val item = searchAnimeSource(entry, this.asked)
        if (current == searches) put(item)
    }

    private fun put(item: AnimeSearchSourceResult) {
        results = results.map { if (it.entry.source.id == item.entry.source.id) item else it }
    }
}

private suspend fun searchAnimeSource(entry: RegisteredAnimeSource, query: String): AnimeSearchSourceResult {
    val source = entry.source
    val started = System.nanoTime()
    return try {
        val titles = withContext(Dispatchers.IO) {
            source.withSourceHealth(listing = true) { source.getSearchAnime(1, query, source.getFilterList()) }
                .animes.distinctBy(SAnime::url)
        }
        AnimeSearchSourceResult(entry, titles, GlobalSearchStats.elapsedMillis(started, System.nanoTime()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        source.logcat(LogPriority.WARN) { "Anime search failed for source ${source.id} (${e.javaClass.simpleName})" }
        AnimeSearchSourceResult(entry, failed = true, error = e)
    } catch (e: LinkageError) {
        source.logcat(LogPriority.WARN) { "Incompatible anime source ${source.id} (${e.javaClass.simpleName})" }
        AnimeSearchSourceResult(entry, failed = true, error = e)
    }
}

/** The anime part of a global search: alone on the Anime pill, or beside the books of [books] on All. */
@Composable
internal fun rememberAnimeGlobalSearch(allowed: Boolean, books: SearchViewModel.State): AnimeGlobalSearch? {
    if (!allowed || !TsuzukiAnime.enabled || TsuzukiTheme.tokens.style == TsuzukiStyle.NONE) return null
    val available by rememberAnimeBrowseSources()
    val (_, pins) = rememberAnimeSourcePins()
    val model = viewModel {
        AnimeGlobalSearch().also { model -> AnimeGlobalSearch.consumeAnimeFirst()?.let { model.select(true, it) } }
    }
    val alone = model.selected
    val together = !alone && books.kind == BookSearchKind.ALL
    val submitted = if (together) books.submittedQuery.orEmpty().trim() else model.query
    val filter = books.sourceFilter
    val sources = remember(available, pins, model.pinnedOnly, together, filter) {
        when {
            !together -> selectAnimeSearchSources(available, pins, model.pinnedOnly)
            // Groups are made of book sources.
            filter is SourceFilter.Group -> emptyList()
            // Without a pinned anime source all are searched, as on the Anime pill.
            else -> selectAnimeSearchSources(
                available,
                pins,
                pinnedOnly = filter == SourceFilter.PinnedOnly && available.any { it.source.id.toString() in pins },
            )
        }
    }
    LaunchedEffect(alone, together, submitted, model.revision, sources) {
        if (alone || together) model.search(sources, submitted)
    }
    return model.takeIf { showAnimeGlobalSearch(TsuzukiAnime.enabled, available.size) }
}

/** Says why the page is empty when "Pinned" was chosen and nothing is pinned. */
@Composable
internal fun NoPinnedSourcesText() {
    Text(
        tsuzukiMenuLabel(stringResource(MR.strings.no_pinned_sources)),
        Modifier.padding(16.dp),
        color = TsuzukiTheme.tokens.mutedText,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** The time of a search in [books] and, on All, the [anime] sources beside them. Null while one is still running. */
internal fun searchElapsed(books: Long?, anime: AnimeGlobalSearch?): Long? {
    if (anime == null || anime.results.isEmpty()) return books
    return anime.elapsedMillis?.let { millis -> books?.let { maxOf(it, millis) } }
}

/** All, Novels, Manga and Anime, without the kinds that are switched off. */
@Composable
internal fun SearchMediaPills(
    anime: AnimeGlobalSearch?,
    books: SearchViewModel.State,
    onChangeKind: (BookSearchKind) -> Unit,
) {
    val hideManga by remember { Injekt.get<BasePreferences>().hideMangaUi }.collectAsState()
    val kinds = searchKinds(hideManga, hasAnime = anime != null)
    if (kinds.size < 2) return
    TsuzukiPillRow(
        labels = kinds.map { kind ->
            stringResource(
                when (kind) {
                    BookSearchKind.ALL -> MR.strings.all
                    BookSearchKind.NOVELS -> TDMR.strings.label_novels
                    BookSearchKind.MANGA -> TDMR.strings.label_manga
                    null -> MR.strings.tsz_anime_media
                },
            )
        },
        selected = kinds.indexOf(if (anime?.selected == true) null else books.kind),
        onClick = { index ->
            val kind = kinds[index]
            anime?.select(kind == null, books.searchQuery)
            if (kind != null) onChangeKind(kind)
        },
    )
}

/** The kinds to choose from; null is anime alone. With one kind there is nothing to choose. */
internal fun searchKinds(hideManga: Boolean, hasAnime: Boolean): List<BookSearchKind?> {
    val single = listOfNotNull(BookSearchKind.NOVELS, BookSearchKind.MANGA.takeIf { !hideManga }) +
        if (hasAnime) listOf(null) else emptyList()
    return if (single.size < 2) single else listOf(BookSearchKind.ALL) + single
}

@Composable
internal fun AnimeSearchFilterPills(model: AnimeGlobalSearch) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TsuzukiPill(
            text = stringResource(MR.strings.pinned_sources),
            selected = model.pinnedOnly,
            onClick = { model.pinnedOnly = true },
        )
        TsuzukiPill(
            text = stringResource(MR.strings.all),
            selected = !model.pinnedOnly,
            onClick = { model.pinnedOnly = false },
        )
        TsuzukiPill(
            text = stringResource(MR.strings.has_results),
            selected = model.hasResultsOnly,
            onClick = { model.hasResultsOnly = !model.hasResultsOnly },
            role = Role.Checkbox,
        )
    }
}

@Composable
internal fun AnimeGlobalSearchResults(
    model: AnimeGlobalSearch,
    padding: PaddingValues,
    onSelect: ((RegisteredAnimeSource, SAnime) -> Unit)? = null,
) {
    val tokens = TsuzukiTheme.tokens
    val actions = rememberAnimeSearchActions(model, onSelect)
    val results = model.results
    val finished = results.count { !it.loading }
    val visible = if (model.hasResultsOnly) results.filter { !it.titles.isNullOrEmpty() } else results

    LazyColumn(contentPadding = padding) {
        if (results.isNotEmpty() && finished < results.size) {
            item(key = "anime-search-progress") {
                TsuzukiProgressBar(
                    progress = finished.toFloat() / results.size,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    thickness = 5.dp,
                    spreadDots = true,
                )
            }
        }
        if (model.query.isNotBlank() && visible.isEmpty() && finished == results.size) {
            item(key = "anime-search-empty") {
                val label = if (results.isEmpty() && model.pinnedOnly) {
                    MR.strings.no_pinned_sources
                } else {
                    MR.strings.no_results_found
                }
                Text(
                    tsuzukiMenuLabel(stringResource(label)),
                    Modifier.padding(16.dp),
                    color = tokens.mutedText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        items(visible, key = { it.entry.source.id }) { result -> AnimeSearchRow(actions, result) }
    }
}

/** What the rows of anime sources share: the titles in the library, and what a tap does. */
internal class AnimeSearchActions(
    val model: AnimeGlobalSearch,
    val saved: State<Set<Pair<Long, String>>>,
    /** Null where a title is chosen instead of opened. */
    val openSource: ((AnimeSource) -> Unit)?,
    val openTitle: (RegisteredAnimeSource, SAnime) -> Unit,
    val retry: (RegisteredAnimeSource) -> Unit,
)

@Composable
internal fun rememberAnimeSearchActions(
    model: AnimeGlobalSearch,
    onSelect: ((RegisteredAnimeSource, SAnime) -> Unit)? = null,
): AnimeSearchActions {
    val context = LocalContext.current
    // In place from the main Global search, like book results; the details Activity elsewhere.
    val openDetails = eu.kanade.presentation.tsuzuki.anime.rememberAnimeDetailsOpener()
    val scope = rememberCoroutineScope()
    val library = remember { Injekt.get<AnimeLibraryStore>() }
    val saved = remember(library) {
        library.observeLibrary().map { entries -> entries.mapTo(hashSetOf()) { it.anime.source to it.anime.url } }
    }.collectAsState(emptySet<Pair<Long, String>>())
    val openError = stringResource(MR.strings.unknown_error)
    var opening by remember { mutableStateOf(false) }
    return AnimeSearchActions(
        model = model,
        saved = saved,
        openSource = if (onSelect == null) {
            { source -> openAnimeCatalogue(context, source.id, query = model.asked) }
        } else {
            null
        },
        openTitle = onSelect ?: { entry, title ->
            if (!opening) {
                opening = true
                scope.launch {
                    try {
                        openDetails(library.cacheSearchResult(entry.source.id, title))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.WARN, e) { "Could not open the anime result" }
                        Toast.makeText(context, openError, Toast.LENGTH_SHORT).show()
                    } finally {
                        opening = false
                    }
                }
            }
        },
        retry = { entry -> scope.launch { model.retry(entry) } },
    )
}

/** The anime sources in a list of all kinds, those with results first. */
internal fun LazyListScope.animeSearchRows(actions: AnimeSearchActions, hasResultsOnly: Boolean) {
    val (found, rest) = actions.model.results.partition { !it.titles.isNullOrEmpty() }
    // Books and anime have their own ids, so they could be the same.
    items(if (hasResultsOnly) found else found + rest, key = { "anime-${it.entry.source.id}" }) { result ->
        AnimeSearchRow(actions, result)
    }
}

@Composable
private fun AnimeSearchRow(actions: AnimeSearchActions, result: AnimeSearchSourceResult) {
    val source = result.entry.source
    val found = result.elapsedMillis?.let {
        stringResource(
            MR.strings.tsz_search_results_time,
            result.titles.orEmpty().size,
            GlobalSearchStats.formatSeconds(it),
        )
    }
    val subtitle = listOfNotNull(
        LocaleHelper.getLocalizedDisplayName(source.lang).takeIf(String::isNotBlank),
        found,
    ).joinToString(" · ")
    TsuzukiGlobalSearchResultItem(
        title = "${source.name} · ${stringResource(MR.strings.tsz_anime_media)}",
        subtitle = subtitle,
        onClick = actions.openSource?.let { open -> { open(source) } },
    ) {
        if (result.loading) {
            TsuzukiLoadingStages(
                what = source.name,
                steps = listOf(stringResource(MR.strings.tsz_error_fetch)),
                currentStep = 0,
                operationKey = actions.model.revision to source.id,
                onRetry = null,
            )
        }
        result.error?.let { error ->
            TsuzukiErrorState(
                error = error,
                whatFailed = source.name,
                onRetry = { actions.retry(result.entry) },
            )
        }
        if (result.titles?.isEmpty() == true) EmptyResultItem()
        if (!result.titles.isNullOrEmpty()) {
            // As the row of a book source.
            LazyRow(
                contentPadding = PaddingValues(MaterialTheme.padding.small),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
            ) {
                items(result.titles, key = SAnime::url) { title ->
                    val inLibrary = (source.id to title.url) in actions.saved.value
                    Box(Modifier.width(96.dp)) {
                        MangaComfortableGridItem(
                            coverData = null,
                            title = title.title,
                            titleMaxLines = 3,
                            coverBadgeStart = { InLibraryBadge(enabled = inLibrary) },
                            coverAlpha = if (inLibrary) {
                                CommonMangaItemDefaults.BrowseFavoriteCoverAlpha
                            } else {
                                1f
                            },
                            cover = { AnimeCover(source, title, it) },
                            onLongClick = null,
                            onClick = { actions.openTitle(result.entry, title) },
                        )
                    }
                }
            }
        }
    }
}
