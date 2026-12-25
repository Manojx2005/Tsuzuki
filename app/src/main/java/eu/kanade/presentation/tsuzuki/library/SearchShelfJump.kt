package eu.kanade.presentation.tsuzuki.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** The shelf a finished search should open, or null to stay: only when the open one has no match and another does. */
internal fun shelfWithMatches(matches: List<Int>, open: Int): Int? {
    if ((matches.getOrNull(open) ?: 0) > 0) return null
    return matches.indexOfFirst { it > 0 }.takeIf { it >= 0 }
}

/** Moves once for each search, so the reader can still look at the empty shelves afterwards. */
@Composable
internal fun OpenShelfWithMatches(
    searchQuery: String?,
    isQueryRunning: Boolean,
    matches: () -> List<Int>,
    open: () -> Int,
    scrollTo: suspend (Int) -> Unit,
) {
    var answered by rememberSaveable { mutableStateOf(searchQuery) }
    LaunchedEffect(searchQuery, isQueryRunning) {
        if (isQueryRunning || answered == searchQuery) return@LaunchedEffect
        answered = searchQuery
        if (!searchQuery.isNullOrEmpty()) shelfWithMatches(matches(), open())?.let { scrollTo(it) }
    }
}
