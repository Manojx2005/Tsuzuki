package eu.kanade.presentation.tsuzuki.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.tileFill
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.ReadingDays
import eu.kanade.tachiyomi.tsuzuki.currentDays
import eu.kanade.tachiyomi.tsuzuki.minutesOn
import tachiyomi.domain.history.anime.model.AnimeHistoryDisplay
import tachiyomi.domain.history.anime.repository.AnimeHistoryRepository
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import java.util.Calendar
import androidx.compose.ui.res.stringResource as androidStringResource

/** What the History board's stat tiles show. */
internal data class HistoryStats(val todayMinutes: Int, val chaptersToday: Int)

/**
 * Today's reading: the time from [readingMs] (milliseconds per day, as on Home and in Statistics) and the chapters last
 * read today. A history row holds the time of its chapter over all days, so it can't tell how long today was.
 */
internal fun historyStats(
    history: List<HistoryWithRelations>,
    readingMs: Map<LocalDate, Long>,
    today: LocalDate,
    startOfToday: Long,
): HistoryStats = HistoryStats(
    todayMinutes = readingMs.minutesOn(today),
    chaptersToday = history.filter { (it.readAt?.time ?: 0L) >= startOfToday }.distinctBy { it.chapterId }.size,
)

internal fun startOfToday(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Board "History": Today and Chapters tiles above the list. Subscribes on its own, independent of list paging. */
@Composable
fun TsuzukiHistoryStatsTiles(modifier: Modifier = Modifier) {
    val history by remember { Injekt.get<GetHistory>().subscribe(query = "", limit = 500) }
        .collectAsState(initial = emptyList())
    val today by remember { currentDays() }.collectAsState(initial = LocalDate.now())
    val readingDays = remember { Injekt.get<ReadingDays>() }
    val daysRaw by remember { readingDays.changes() }.collectAsState(initial = "")
    val days = remember(daysRaw) { readingDays.days() }
    val stats = remember(history, days, today) { historyStats(history, days, today, startOfToday()) }
    val streak = remember(days, today) { ReadingDays.streak(days, today) }
    StatTilesRow(modifier) {
        StatTile(
            stringResource(MR.strings.tsz_today),
            stats.todayMinutes,
            stringResource(MR.strings.tsz_min),
            Modifier.weight(1f),
        )
        StatTile(
            stringResource(MR.strings.tsz_chapters),
            stats.chaptersToday,
            stringResource(MR.strings.tsz_ch),
            Modifier.weight(1f),
        )
        StatTile(
            stringResource(MR.strings.tsz_streak),
            streak,
            stringResource(MR.strings.tsz_days),
            Modifier.weight(1f),
        )
    }
}

/** Anime pill (AP9): today's watch time and episodes, and the watch streak (a day counts from one minute watched). */
internal data class AnimeHistoryStats(val todayMinutes: Int, val episodesToday: Int, val streak: Int)

/** [watchSeconds] is seconds watched per day (the watch-days table); [rows] are the anime History rows. */
internal fun animeHistoryStats(
    rows: List<AnimeHistoryDisplay>,
    watchSeconds: Map<LocalDate, Long>,
    today: LocalDate,
    startOfToday: Long,
): AnimeHistoryStats = AnimeHistoryStats(
    todayMinutes = ((watchSeconds[today] ?: 0L) / 60L).toInt(),
    episodesToday = rows.filter { it.lastSeen.time >= startOfToday }.distinctBy { it.episodeId }.size,
    streak = ReadingDays.streak(watchSeconds.mapValues { it.value * 1_000L }, today),
)

/** Days of watch time read for the streak; a longer run shows as this many days. */
private const val ANIME_STREAK_WINDOW_DAYS = 366L

/** The book History tiles for the Anime pill: Today, Episodes and Streak, from watch time and anime history. */
@Composable
internal fun TsuzukiAnimeHistoryStatsTiles(rows: List<AnimeHistoryDisplay>, modifier: Modifier = Modifier) {
    val today by remember { currentDays() }.collectAsState(initial = LocalDate.now())
    val watchDays by remember(today) {
        Injekt.get<AnimeHistoryRepository>().subscribeWatchDays(today.minusDays(ANIME_STREAK_WINDOW_DAYS), today)
    }.collectAsState(initial = emptyMap())
    val stats = remember(rows, watchDays, today) { animeHistoryStats(rows, watchDays, today, startOfToday()) }
    StatTilesRow(modifier) {
        StatTile(
            stringResource(MR.strings.tsz_today),
            stats.todayMinutes,
            stringResource(MR.strings.tsz_min),
            Modifier.weight(1f),
        )
        StatTile(
            androidStringResource(R.string.tsz_anime_player_episodes),
            stats.episodesToday,
            androidStringResource(R.string.tsz_anime_ep),
            Modifier.weight(1f),
        )
        StatTile(
            stringResource(MR.strings.tsz_streak),
            stats.streak,
            stringResource(MR.strings.tsz_days),
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatTilesRow(modifier: Modifier, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        maxItemsInEachRow = if (LocalDensity.current.fontScale >= 1.5f) 1 else 3,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun StatTile(label: String, value: Int, unit: String, modifier: Modifier) {
    val t = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.heightIn(min = 104.dp).clip(shape).then(tileFill(t, shape))
            .padding(14.dp),
    ) {
        Text(
            t.case(label),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "$value",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp, lineHeight = 40.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                t.case(unit),
                modifier = Modifier.align(Alignment.Bottom).padding(bottom = 3.dp),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
