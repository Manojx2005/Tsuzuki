package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.source.model.Filter
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** A group with more filters than this gets a search field; fewer are quicker to look through. */
internal const val FILTER_GROUP_SEARCH_ABOVE = 15

/** More than any screen shows, which makes the list put the search field at its top. */
private val SEARCH_RESULTS_ROOM = 2000.dp

/**
 * The rows of a filter group, with a search field over a long one. The text only decides which rows show: it is kept
 * here, never in a filter, and a filter that is set stays in sight. Rows keep their own place as key, because a
 * filter's equality changes with its value.
 */
@Composable
internal fun <T> SearchableFilterGroup(
    filters: List<T>,
    name: (T) -> String,
    isSet: (T) -> Boolean,
    row: @Composable (T) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val searchable = filters.size > FILTER_GROUP_SEARCH_ABOVE
    if (searchable) FilterGroupSearchField(query, onChange = { query = it })
    val shown = filtersMatching(filters, if (searchable) query else "", name, isSet)
    shown.forEach { (index, filter) -> key(index) { row(filter) } }
    if (shown.isEmpty() && filters.isNotEmpty()) {
        Text(
            tsuzukiMenuLabel(stringResource(MR.strings.no_results_found)),
            color = TsuzukiTheme.tokens.mutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroupSearchField(query: String, onChange: (String) -> Unit) {
    val tokens = TsuzukiTheme.tokens
    var focused by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.isImeVisible
    val view = remember { BringIntoViewRequester() }
    val room = with(LocalDensity.current) { SEARCH_RESULTS_ROOM.toPx() }
    // Asks for the rows under it too, so it goes to the top and the keyboard doesn't cover what it finds.
    LaunchedEffect(focused, keyboard, query) {
        if (focused && keyboard) view.bringIntoView(Rect(0f, 0f, 1f, room))
    }
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(view)
            .onFocusChanged { focused = it.isFocused },
        textStyle = MaterialTheme.typography.bodyMedium,
        placeholder = { Text(tsuzukiMenuLabel(stringResource(MR.strings.action_search))) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (query.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Outlined.Close, stringResource(MR.strings.action_reset))
                }
            }
        },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = tokens.accent,
            unfocusedBorderColor = tokens.track,
            cursorColor = tokens.accent,
        ),
    )
}

/** The [filters] whose name contains [query], and those that are set, each with its place in the group. */
internal fun <T> filtersMatching(
    filters: List<T>,
    query: String,
    name: (T) -> String,
    isSet: (T) -> Boolean,
): List<IndexedValue<T>> {
    val needle = query.trim()
    return filters.withIndex().filter { (_, filter) ->
        needle.isEmpty() || name(filter).contains(needle, ignoreCase = true) || isSet(filter)
    }
}

/** A choice always has a value, and only the source knows which one means "any", so it counts as set. */
internal fun Filter<*>.isSet(): Boolean = when (this) {
    is Filter.CheckBox -> state
    is Filter.TriState -> !isIgnored()
    is Filter.Text -> state.isNotBlank()
    is Filter.Select<*> -> true
    is Filter.Sort -> state != null
    is Filter.Group<*> -> state.any { it is Filter<*> && it.isSet() }
    is Filter.Header, is Filter.Separator -> false
}

internal fun AnimeFilter<*>.isSet(): Boolean = when (this) {
    is AnimeFilter.CheckBox -> state
    is AnimeFilter.TriState -> !isIgnored()
    is AnimeFilter.Text -> state.isNotBlank()
    is AnimeFilter.Select<*> -> true
    is AnimeFilter.Sort -> state != null
    is AnimeFilter.Group<*> -> state.any { it is AnimeFilter<*> && it.isSet() }
    is AnimeFilter.Header, is AnimeFilter.Separator -> false
}
