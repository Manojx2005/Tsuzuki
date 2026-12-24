package eu.kanade.presentation.tsuzuki.anime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.getCategoriesLabel
import eu.kanade.presentation.more.settings.widget.TriStateListDialog
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeShelfRulePreferences
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.animeDownloadNewEpisodes
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.core.common.preference.Preference as PreferenceData
import tachiyomi.presentation.core.i18n.stringResource as mokoString

// The anime rows beside the book library's per-category settings; each is null while anime is off.

/** Settings › Library: which shelves a library update refreshes. */
@Composable
internal fun animeUpdateShelvesPreference(): Preference.PreferenceItem.TextPreference? {
    if (!TsuzukiAnime.enabled) return null
    val rules = remember { AnimeShelfRulePreferences(Injekt.get()) }
    return animeShelfRulePreference(
        title = stringResource(R.string.tsz_anime_lib_update_shelves),
        message = MR.strings.pref_library_update_categories_details,
        included = rules.updateIncluded,
        excluded = rules.updateExcluded,
    )
}

/** Settings › Downloads: which shelves "Download new anime episodes" covers. */
@Composable
internal fun animeDownloadNewShelvesPreference(): Preference.PreferenceItem.TextPreference? {
    if (!TsuzukiAnime.enabled) return null
    val rules = remember { AnimeShelfRulePreferences(Injekt.get()) }
    val downloadNew by remember { animeDownloadNewEpisodes(Injekt.get()) }.collectAsState()
    return animeShelfRulePreference(
        title = stringResource(R.string.tsz_anime_lib_download_shelves),
        message = MR.strings.pref_download_new_categories_details,
        included = rules.downloadNewIncluded,
        excluded = rules.downloadNewExcluded,
        enabled = downloadNew,
    )
}

/** Settings › Library: where a show goes when it is added. */
@Composable
internal fun animeDefaultShelfPreference(): Preference.PreferenceItem.ListPreference<Int>? {
    if (!TsuzukiAnime.enabled) return null
    val ask = mokoString(MR.strings.default_category_summary)
    val entries = mapOf(AnimeShelfRulePreferences.ASK_FOR_SHELF to ask) +
        rememberAnimeShelves().associate { it.id.toInt() to it.visualName }
    return Preference.PreferenceItem.ListPreference(
        preference = remember { AnimeShelfRulePreferences(Injekt.get()).defaultShelf },
        entries = entries,
        title = stringResource(R.string.tsz_anime_lib_default_shelf),
        // A shelf that no longer exists asks again.
        subtitleProvider = { value, choices -> choices[value] ?: ask },
    )
}

/** Settings › Downloads: lets "Delete anime episodes after watching" remove bookmarked ones too. */
@Composable
internal fun animeDeleteBookmarkedPreference(): Preference.PreferenceItem.SwitchPreference? {
    if (!TsuzukiAnime.enabled) return null
    return Preference.PreferenceItem.SwitchPreference(
        preference = remember { AnimeShelfRulePreferences(Injekt.get()).deleteBookmarked },
        title = stringResource(R.string.tsz_anime_lib_delete_bookmarked),
    )
}

/** Settings › Downloads: shelves whose watched episodes are never deleted automatically. */
@Composable
internal fun animeDeleteExcludedShelvesPreference(): Preference.PreferenceItem.MultiSelectListPreference<String>? {
    if (!TsuzukiAnime.enabled) return null
    return Preference.PreferenceItem.MultiSelectListPreference(
        preference = remember { AnimeShelfRulePreferences(Injekt.get()).deleteExcluded },
        entries = rememberAnimeShelves().associate { it.id.toString() to it.visualName },
        title = stringResource(R.string.tsz_anime_lib_delete_excluded),
    )
}

/** The include / exclude row and dialog the book library uses for its categories. */
@Composable
private fun animeShelfRulePreference(
    title: String,
    message: StringResource,
    included: PreferenceData<Set<String>>,
    excluded: PreferenceData<Set<String>>,
    enabled: Boolean = true,
): Preference.PreferenceItem.TextPreference {
    val shelves = rememberAnimeShelves()
    val include by included.collectAsState()
    val exclude by excluded.collectAsState()
    var showDialog by rememberSaveable { mutableStateOf(false) }
    if (showDialog && shelves.isNotEmpty()) {
        TriStateListDialog(
            title = title,
            message = mokoString(message),
            items = shelves,
            initialChecked = shelves.filter { it.id.toString() in include },
            initialInversed = shelves.filter { it.id.toString() in exclude },
            itemLabel = { it.visualName },
            onDismissRequest = { showDialog = false },
            onValueChanged = { newIncluded, newExcluded ->
                included.set(newIncluded.mapTo(mutableSetOf()) { it.id.toString() })
                excluded.set(newExcluded.mapTo(mutableSetOf()) { it.id.toString() })
                showDialog = false
            },
        )
    }
    return Preference.PreferenceItem.TextPreference(
        title = title,
        subtitle = getCategoriesLabel(allCategories = shelves, included = include, excluded = exclude),
        enabled = enabled,
        onClick = { showDialog = true },
    )
}

/** The anime shelves as categories, for the shared category label and dialog. */
@Composable
private fun rememberAnimeShelves(): List<Category> {
    val shelves by remember { Injekt.get<AnimeLibraryStore>().observeShelves() }.collectAsState(emptyList())
    return remember(shelves) {
        shelves.map { Category(id = it.id, name = it.name, order = it.order, flags = it.flags) }
    }
}
