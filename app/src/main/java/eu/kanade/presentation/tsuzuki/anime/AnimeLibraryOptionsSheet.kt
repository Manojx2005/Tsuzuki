package eu.kanade.presentation.tsuzuki.anime

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.TabTitle
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryDisplay
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryOptionPreferences
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibrarySort
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking
import kotlinx.coroutines.flow.combine
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.BaseSortItem
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.random.Random
import tachiyomi.presentation.core.i18n.stringResource as mokoString

/**
 * AP8: the anime library's Filter / Sort / Display sheet, in the book library sheet's design (TabbedDialog with the
 * shared settings rows). Shelves are edited from the sheet's overflow menu, as books' categories are.
 */
@Composable
internal fun AnimeLibraryOptionsSheet(
    preferences: AnimeLibraryOptionPreferences,
    onDismiss: () -> Unit,
    onEditShelves: () -> Unit,
) {
    TabbedDialog(
        onDismissRequest = onDismiss,
        tabTitles = listOf(
            TabTitle.Text(mokoString(MR.strings.action_filter)),
            TabTitle.Text(mokoString(MR.strings.action_sort)),
            TabTitle.Text(mokoString(MR.strings.action_display)),
        ),
        tabOverflowMenuContent = { close ->
            DropdownMenuItem(
                text = { Text(mokoString(MR.strings.tsz_anime_shelves)) },
                onClick = {
                    close()
                    onEditShelves()
                },
            )
        },
    ) { page ->
        Column(Modifier.padding(vertical = 8.dp).verticalScroll(rememberScrollState())) {
            when (page) {
                0 -> FilterPage(preferences)
                1 -> SortPage(preferences)
                else -> DisplayPage(preferences)
            }
        }
    }
}

@Composable
private fun FilterPage(preferences: AnimeLibraryOptionPreferences) {
    listOf(
        mokoString(MR.strings.label_downloaded) to preferences.downloaded,
        stringResource(R.string.tsz_anime_unwatched) to preferences.unwatched,
        mokoString(MR.strings.label_started) to preferences.started,
        mokoString(MR.strings.completed) to preferences.completed,
        mokoString(MR.strings.action_filter_bookmarked) to preferences.bookmarked,
    ).forEach { (label, preference) -> FilterRow(label, preference) }
    // As for books: one row per tracker once more than one is signed in.
    val trackers = rememberSignedInAnimeTrackers()
    if (trackers.size > 1) {
        HeadingItem(MR.strings.action_filter_tracked)
        trackers.forEach { tracker ->
            FilterRow(tracker.name, remember(tracker.id) { preferences.tracker(tracker.id) })
        }
    } else {
        FilterRow(mokoString(MR.strings.action_filter_tracked), preferences.tracked)
    }
}

@Composable
private fun FilterRow(label: String, preference: Preference<TriState>) {
    val state by preference.collectAsState()
    TriStateItem(label = label, state = state, onClick = { preference.set(state.next()) })
}

/** The anime trackers signed in to now. */
@Composable
internal fun rememberSignedInAnimeTrackers(): List<Tracker> {
    val services = remember { Injekt.get<AnimeTracking>().services }
    val signedIn by remember(services) {
        combine(services.map { it.isLoggedInFlow }) { states -> services.filterIndexed { index, _ -> states[index] } }
    }.collectAsState(remember(services) { services.filter { it.isLoggedIn } })
    return signedIn
}

@Composable
private fun SortPage(preferences: AnimeLibraryOptionPreferences) {
    val sort by preferences.sort.collectAsState()
    val descending by preferences.descending.collectAsState()
    val fields = listOf(
        AnimeLibrarySort.TITLE to mokoString(MR.strings.action_sort_alpha),
        AnimeLibrarySort.LAST_WATCHED to stringResource(R.string.tsz_anime_sort_last_watched),
        AnimeLibrarySort.LATEST_EPISODE to stringResource(R.string.tsz_anime_sort_latest_episode),
        AnimeLibrarySort.UNWATCHED to stringResource(R.string.tsz_anime_sort_unwatched_count),
        AnimeLibrarySort.DATE_ADDED to mokoString(MR.strings.action_sort_date_added),
        AnimeLibrarySort.TOTAL_EPISODES to stringResource(R.string.tsz_anime_sort_total_episodes),
        AnimeLibrarySort.NEXT_AIRING to stringResource(R.string.tsz_anime_lib_sort_airing),
        AnimeLibrarySort.TRACKER_SCORE to mokoString(MR.strings.action_sort_tracker_score),
    )
    val signedIn = rememberSignedInAnimeTrackers().isNotEmpty()
    fields.filter { (field) -> signedIn || field != AnimeLibrarySort.TRACKER_SCORE }.forEach { (field, label) ->
        SortItem(label = label, sortDescending = descending.takeIf { sort == field }) {
            if (sort == field) {
                preferences.descending.set(!descending)
            } else {
                preferences.sort.set(field)
                preferences.descending.set(false)
            }
        }
    }
    // Tapping it again deals a new order, as in the book library.
    BaseSortItem(
        label = mokoString(MR.strings.action_sort_random),
        icon = Icons.Default.Refresh.takeIf { sort == AnimeLibrarySort.RANDOM },
    ) {
        preferences.randomSeed.set(Random.nextInt())
        preferences.sort.set(AnimeLibrarySort.RANDOM)
    }
}

@Composable
private fun DisplayPage(preferences: AnimeLibraryOptionPreferences) {
    val display by preferences.display.collectAsState()
    listOf(
        AnimeLibraryDisplay.COMPACT to mokoString(MR.strings.action_display_grid),
        AnimeLibraryDisplay.GRID to mokoString(MR.strings.action_display_comfortable_grid),
        AnimeLibraryDisplay.COVER_ONLY to mokoString(MR.strings.action_display_cover_only_grid),
        AnimeLibraryDisplay.LIST to mokoString(MR.strings.action_display_list),
    ).forEach { (mode, label) ->
        RadioItem(label = label, selected = display == mode) { preferences.display.set(mode) }
    }
    // The book library's column setting (per orientation), shared so both libraries line up.
    val libraryPreferences = remember { Injekt.get<LibraryPreferences>() }
    if (display != AnimeLibraryDisplay.LIST) {
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val columnPreference = remember(landscape) {
            if (landscape) libraryPreferences.landscapeColumns else libraryPreferences.portraitColumns
        }
        val columns by columnPreference.collectAsState()
        SliderItem(
            value = columns,
            valueRange = 0..15,
            label = mokoString(MR.strings.pref_library_columns),
            valueString = if (columns > 0) columns.toString() else mokoString(MR.strings.label_auto),
            onChange = columnPreference::set,
        )
    }

    // The same switches as the book library's, which both libraries follow.
    HeadingItem(MR.strings.overlay_header)
    CheckboxItem(mokoString(MR.strings.label_downloaded), libraryPreferences.downloadBadge)
    CheckboxItem(stringResource(R.string.tsz_anime_unwatched), libraryPreferences.unreadBadge)
    CheckboxItem(mokoString(MR.strings.action_display_local_badge), libraryPreferences.localBadge)
    CheckboxItem(mokoString(MR.strings.action_display_language_badge), libraryPreferences.languageBadge)
    CheckboxItem(
        stringResource(R.string.tsz_anime_lib_continue_button),
        libraryPreferences.showContinueReadingButton,
    )
    HeadingItem(MR.strings.tabs_header)
    CheckboxItem(mokoString(MR.strings.action_display_show_tabs), libraryPreferences.categoryTabs)
    CheckboxItem(mokoString(MR.strings.action_display_show_number_of_items), libraryPreferences.categoryNumberOfItems)
}
