package eu.kanade.presentation.tsuzuki.upcoming

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import eu.kanade.presentation.tsuzuki.anime.rememberAnimeDetailsOpener
import eu.kanade.presentation.util.rememberTimestampFormatter
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.toSourceAnime
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeCover
import eu.kanade.tachiyomi.tsuzuki.upcoming.UpcomingAnime
import eu.kanade.tachiyomi.tsuzuki.upcoming.observeUpcomingAnime
import eu.kanade.tachiyomi.tsuzuki.upcoming.upcomingAnimeByDate
import eu.kanade.tachiyomi.tsuzuki.upcoming.upcomingAnimeReminderPreferences
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.ZoneId

/** The library shows of the Upcoming calendar, by day, with their reminders. Empty while anime is off. */
internal class UpcomingAnimeRows(
    val byDate: Map<LocalDate, List<UpcomingAnime>> = emptyMap(),
    val reminders: Set<String> = emptySet(),
    val setReminder: (Long, Boolean) -> Unit = { _, _ -> },
    val open: (Long) -> Unit = {},
)

@Composable
internal fun rememberUpcomingAnimeRows(): UpcomingAnimeRows {
    if (LocalInspectionMode.current || !TsuzukiAnime.enabled) return remember { UpcomingAnimeRows() }
    val upcoming by remember {
        observeUpcomingAnime(Injekt.get<AnimeLibraryStore>(), Injekt.get<AnimeTracking>())
    }.collectAsState(emptyList())
    val byDate = remember(upcoming) { upcomingAnimeByDate(upcoming, TimeZone.currentSystemDefault()) }
    val (reminders, setReminder) = upcomingReminderControls(::upcomingAnimeReminderPreferences)
    return UpcomingAnimeRows(byDate, reminders, setReminder, rememberAnimeDetailsOpener())
}

/** The day's [shows] after its books, in the same tile group: rows [firstIndex] to [lastIndex]. */
internal fun LazyListScope.upcomingAnimeRows(
    rows: UpcomingAnimeRows,
    shows: List<UpcomingAnime>,
    firstIndex: Int,
    lastIndex: Int,
) {
    itemsIndexed(
        shows,
        // Anime and book ids overlap.
        key = { _, show -> "upcoming-anime-${show.anime.id}" },
        contentType = { _, _ -> "upcoming_anime" },
    ) { index, show ->
        val anime = show.anime
        val sources = remember { Injekt.get<AnimeSourceManager>() }
        val cover = remember(anime) { anime.toSourceAnime() }
        UpcomingRow(
            title = anime.title,
            first = firstIndex + index == 0,
            last = firstIndex + index == lastIndex,
            reminder = anime.id.toString() in rows.reminders,
            onReminder = { rows.setReminder(anime.id, it) },
            onClick = { rows.open(anime.id) },
            detail = upcomingAnimeDetail(show),
        ) { AnimeCover(sources.get(anime.source)?.source, cover, it) }
    }
}

/** "Ep 5 · 23:30" for a known date, "Estimated" for one worked out from earlier releases. */
@Composable
private fun upcomingAnimeDetail(show: UpcomingAnime): String {
    if (show.estimated) return stringResource(R.string.tsz_anime_more_estimated)
    val time = rememberTimestampFormatter()
        .format(Instant.ofEpochMilli(show.time).atZone(ZoneId.systemDefault()))
    val episode = show.episode?.let { stringResource(R.string.tsz_anime_history_episode, it.toString()) }
    return listOfNotNull(episode, time).joinToString(" · ")
}
