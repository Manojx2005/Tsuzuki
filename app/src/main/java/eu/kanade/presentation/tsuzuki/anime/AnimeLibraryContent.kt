package eu.kanade.presentation.tsuzuki.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.tsuzuki.components.PREWARM_DELAY_MS
import eu.kanade.presentation.tsuzuki.components.PrewarmFlow
import eu.kanade.presentation.tsuzuki.components.WarmFlows
import eu.kanade.presentation.tsuzuki.components.rememberWarmFlows
import eu.kanade.presentation.tsuzuki.updates.airingDay
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryEntry
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryOptionPreferences
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibrarySort
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeTrackSummary
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeUpdateEpisode
import eu.kanade.tachiyomi.tsuzuki.anime.ContinueAnime
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.preview.prefetchWatchPictures
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeNextAiring
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import tachiyomi.domain.category.anime.model.AnimeCategory
import tachiyomi.domain.history.anime.repository.AnimeHistoryRepository
import tachiyomi.domain.source.anime.repository.AnimeSourceRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Clock

/** Everything the anime library is built from, so its first frame has the right shelf, order and scroll position. */
internal data class AnimeLibraryContent(
    val entries: List<AnimeLibraryEntry>,
    val shelves: List<AnimeCategory>,
    val tracks: List<AnimeTrackSummary>,
    val aniList: Map<Long, AnimeNextAiring>,
    /** Episodes the sources date in the future; read only while the library is sorted by them. */
    val dated: List<AnimeUpdateEpisode>,
    /** Uninstalled sources included, for the search. */
    val sourceNames: Map<Long, String>,
)

/** Home › Watch: the resume card comes together with the library, not above it a moment later. */
internal data class AnimeWatchContent(val hero: ContinueAnime?, val entries: List<AnimeLibraryEntry>)

internal fun WarmFlows.animeLibrary(): StateFlow<List<AnimeLibraryEntry>?> =
    get("anime-library") { Injekt.get<AnimeLibraryStore>().observeLibrary() }

internal fun WarmFlows.animeLibraryContent(): StateFlow<AnimeLibraryContent?> = get("anime-library-content") {
    val store = Injekt.get<AnimeLibraryStore>()
    val sources = Injekt.get<AnimeSourceRepository>()
    animeLibraryContentFlow(
        entries = animeLibrary().filterNotNull(),
        shelves = store.observeShelves(),
        tracks = store.observeTrackSummaries(),
        aniList = Injekt.get<AnimeTracking>().airing.observe(),
        sort = AnimeLibraryOptionPreferences(Injekt.get()).sort.changes(),
        airingFrom = { store.observeAiringEpisodes(System.currentTimeMillis(), Long.MAX_VALUE) },
        sourceNames = AnimeSourceManager.extensionChanges.map { _ ->
            sources.awaitAll().associate { it.id to it.name }
        },
    )
}

internal fun WarmFlows.animeWatch(): StateFlow<AnimeWatchContent?> = get("anime-watch") {
    combine(
        Injekt.get<AnimeLibraryStore>().observeWatchHero(),
        animeLibrary().filterNotNull(),
        ::AnimeWatchContent,
    )
}

/** New episodes of the last three months. */
internal fun WarmFlows.animeNewEpisodes(): StateFlow<List<AnimeUpdateEpisode>?> = get("anime-new-episodes") {
    flow {
        val since = Clock.System.now().minus(3, DateTimeUnit.MONTH, TimeZone.currentSystemDefault())
        emitAll(Injekt.get<AnimeLibraryStore>().observeNewEpisodes(since.toEpochMilliseconds()))
    }
}

internal fun WarmFlows.animeAiring(day: LongRange): StateFlow<List<AnimeUpdateEpisode>?> =
    get("anime-airing-${day.first}") {
        Injekt.get<AnimeLibraryStore>().observeAiringEpisodes(day.first, day.last + 1)
    }

internal fun WarmFlows.animeWatchDays(day: LocalDate): StateFlow<Map<LocalDate, Long>?> =
    get("anime-watch-days-$day") { Injekt.get<AnimeHistoryRepository>().subscribeWatchDays(day, day) }

/** Whether the library has any anime, which decides if Updates and Browse have an Anime page. */
internal fun WarmFlows.hasAnimeFavorites(): StateFlow<Boolean?> =
    get("anime-has-favorites") { Injekt.get<AnimeLibraryStore>().observeHasFavorites() }

/** For Home › Read: the first switch to Watch opens with the resume card, its picture, the tiles and the covers. */
@Composable
internal fun PrewarmAnimeWatch() {
    if (!TsuzukiAnime.enabled) return
    val warm = rememberWarmFlows()
    val context = LocalContext.current
    LaunchedEffect(warm) {
        delay(PREWARM_DELAY_MS)
        launch { warm.animeNewEpisodes().filterNotNull().first() }
        launch { warm.animeWatchDays(LocalDate.now()).filterNotNull().first() }
        launch { warm.animeAiring(airingDay(Instant.now(), ZoneId.systemDefault())).filterNotNull().first() }
        prefetchWatchPictures(context, warm.animeWatch().filterNotNull().first())
    }
}

/** Emits only once every switch to Anime opens with its covers instead of an empty page. */
@Composable
internal fun PrewarmAnimeLibrary() {
    if (!TsuzukiAnime.enabled) return
    val warm = rememberWarmFlows()
    PrewarmFlow(remember(warm) { warm.animeLibraryContent() })
}

/** Emits only once every part has answered. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun animeLibraryContentFlow(
    entries: Flow<List<AnimeLibraryEntry>>,
    shelves: Flow<List<AnimeCategory>>,
    tracks: Flow<List<AnimeTrackSummary>>,
    aniList: Flow<Map<Long, AnimeNextAiring>>,
    sort: Flow<AnimeLibrarySort>,
    airingFrom: () -> Flow<List<AnimeUpdateEpisode>>,
    sourceNames: Flow<Map<Long, String>>,
): Flow<AnimeLibraryContent> {
    val dated = sort.map { it == AnimeLibrarySort.NEXT_AIRING }.distinctUntilChanged()
        .flatMapLatest { if (it) airingFrom() else flowOf(emptyList()) }
    return combine(
        combine(entries, shelves, ::Pair),
        tracks,
        aniList,
        dated,
        sourceNames,
    ) { (library, shelfList), tracked, airing, episodes, names ->
        AnimeLibraryContent(library, shelfList, tracked, airing, episodes, names)
    }
}
