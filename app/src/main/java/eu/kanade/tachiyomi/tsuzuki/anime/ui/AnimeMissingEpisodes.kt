package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.presentation.core.util.secondaryItemAlpha
import kotlin.math.floor

/** Whole episode numbers absent between [after] and [before]. */
internal data class AnimeEpisodeGap(val after: Int, val before: Int) {
    val count: Int get() = before - after - 1
}

/**
 * The gaps in a show's episode numbers, for both the list markers and the header count (books: missingChaptersCount).
 * Releases of the same episode by several groups count once, 12.5 belongs to 12 and unknown numbers are left out.
 * Nothing before the first episode counts as missing: many sources list a second season as its own show that starts
 * at 13. Numbers too scattered to be a real episode count (a year or a date read as a number) give no gaps.
 */
internal fun animeEpisodeGaps(numbers: List<Double>): List<AnimeEpisodeGap> {
    val known = numbers.mapNotNull(::wholeEpisodeNumber).distinct().sorted()
    val unknown = numbers.count { wholeEpisodeNumber(it) == null }
    if (known.size < 2 || unknown * 2 > numbers.size) return emptyList()
    val range = known.last().toLong() - known.first() + 1
    if (range > known.size * MAX_RANGE_PER_EPISODE || range > MAX_RANGE) return emptyList()
    return known.zipWithNext(::AnimeEpisodeGap).filter { it.count > 0 }
}

/** A row of the episode list: an episode, or how many are missing between its neighbours. */
internal sealed interface AnimeEpisodeRow {
    data class Item(val episode: Episode) : AnimeEpisodeRow
    data class Missing(val gap: AnimeEpisodeGap) : AnimeEpisodeRow
}

/** Puts [gaps] between the [episodes] they separate; the list is in number order, up or down. */
internal fun animeEpisodeRows(episodes: List<Episode>, gaps: List<AnimeEpisodeGap>): List<AnimeEpisodeRow> {
    if (gaps.isEmpty()) return episodes.map(AnimeEpisodeRow::Item)
    val gapSet = gaps.toHashSet()
    return buildList(episodes.size + gaps.size) {
        episodes.forEachIndexed { index, episode ->
            val previous = episodes.getOrNull(index - 1)?.let { wholeEpisodeNumber(it.episodeNumber) }
            val current = wholeEpisodeNumber(episode.episodeNumber)
            if (previous != null && current != null) {
                val between = AnimeEpisodeGap(minOf(previous, current), maxOf(previous, current))
                if (between in gapSet) add(AnimeEpisodeRow.Missing(between))
            }
            add(AnimeEpisodeRow.Item(episode))
        }
    }
}

private fun wholeEpisodeNumber(number: Double): Int? =
    number.takeIf { it.isFinite() && it >= 0 && it <= Int.MAX_VALUE }?.let { floor(it).toInt() }

/** The book list's missing-chapters divider, worded for episodes. */
@Composable
internal fun AnimeMissingEpisodesRow(count: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp).secondaryItemAlpha(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f))
        Text(
            text = tsuzukiMenuLabel(pluralStringResource(R.plurals.tsz_anime_more_missing, count, count)),
            style = MaterialTheme.typography.labelMedium,
        )
        HorizontalDivider(Modifier.weight(1f))
    }
}

private const val MAX_RANGE_PER_EPISODE = 10L
private const val MAX_RANGE = 10_000L
