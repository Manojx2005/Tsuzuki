package eu.kanade.presentation.tsuzuki.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuWeight
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** What a Library search looks at. [anime] marks the ones the anime Library's search follows too. */
internal enum class LibrarySearchOption(
    val label: StringResource,
    val anime: Boolean,
    val preference: (LibraryPreferences) -> Preference<Boolean>,
) {
    ChapterNames(MR.strings.tsz_libsettings_search_chapter_names, false, { it.searchChapterNames }),
    Descriptions(MR.strings.tsz_libsettings_search_descriptions, false, { it.searchChapterContent }),
    AlternativeTitles(MR.strings.tsz_libsettings_search_alt_titles, true, { it.searchAlternativeTitles }),
    Url(MR.strings.tsz_libsettings_search_url, true, { it.searchByUrl }),
    Regex(MR.strings.tsz_libsettings_use_regex, true, { it.useRegexSearch }),
}

internal fun librarySearchOptions(anime: Boolean): List<LibrarySearchOption> =
    LibrarySearchOption.entries.filter { !anime || it.anime }

/**
 * P2.5: the search options, next to the search field and only while searching. The icon takes the accent while an
 * option differs from its default, so a saved one (a regular expression, say) never changes the results unseen.
 */
@Composable
internal fun LibrarySearchOptionsButton(anime: Boolean = false) {
    val preferences = remember { Injekt.get<LibraryPreferences>() }
    val options = remember(anime) { librarySearchOptions(anime).map { it to it.preference(preferences) } }
    val states = options.map { (_, preference) -> preference.collectAsState().value }
    val changed = options.indices.any { states[it] != options[it].second.defaultValue() }
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.Outlined.Tune,
                stringResource(MR.strings.tsz_libsettings_search_options),
                tint = if (changed) MaterialTheme.colorScheme.active else LocalContentColor.current,
            )
        }
        // Stays open, so several options can be changed at once.
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, (option, preference) ->
                val checked = states[index]
                DropdownMenuItem(
                    text = {
                        Text(
                            tsuzukiMenuLabel(stringResource(option.label)),
                            fontWeight = tsuzukiMenuWeight() ?: FontWeight.Normal,
                        )
                    },
                    onClick = { preference.set(!checked) },
                    modifier = Modifier.semantics {
                        role = Role.Checkbox
                        toggleableState = ToggleableState(checked)
                    },
                    trailingIcon = {
                        if (checked) {
                            Icon(Icons.Outlined.Check, null, Modifier.size(20.dp), MaterialTheme.colorScheme.active)
                        }
                    },
                )
            }
        }
    }
}
