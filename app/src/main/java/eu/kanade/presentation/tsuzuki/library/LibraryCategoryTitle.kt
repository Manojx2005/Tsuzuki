package eu.kanade.presentation.tsuzuki.library

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.theme.tsuzuki.OneLineAutoSize
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuWeight
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs

/** The Library title's list of categories. Empty [labels] or a single one means there is nothing to choose. */
@Immutable
data class LibraryCategories(
    val labels: List<String>,
    val counts: List<Int?>,
    val selected: Int,
    val onSelect: (Int) -> Unit,
)

/** Asks the Library's pager for a page. The pager only reads its page when it is created, so a choice needs this. */
@Stable
class LibraryCategoryJump {
    var page by mutableStateOf<Int?>(null)

    @Composable
    fun Follow(scrollTo: suspend (Int) -> Unit) {
        LaunchedEffect(page) {
            val wanted = page ?: return@LaunchedEffect
            try {
                scrollTo(wanted)
            } finally {
                // Also after a finger on the pager stopped the jump, or the same choice would do nothing next time.
                if (page == wanted) page = null
            }
        }
    }
}

/**
 * Owner 2026-12-25: categories live in the Library title instead of a bar of their own. With only the default
 * category the title stays [libraryTitle].
 */
internal fun libraryTitleText(libraryTitle: String, labels: List<String>, selected: Int, onlyDefault: Boolean): String =
    if (onlyDefault) libraryTitle else labels.getOrNull(selected)?.ifBlank { null } ?: libraryTitle

/** The title for the book Library. [firstPageExtra] counts the anime that All shows under its first category. */
@Composable
internal fun libraryToolbarTitle(
    libraryTitle: String,
    categories: List<Category>,
    selected: Int,
    paginated: Boolean,
    count: (Category) -> Int?,
    jump: LibraryCategoryJump,
    firstPageExtra: Int = 0,
): LibraryToolbarTitle {
    val labels = shelfLabels(categories)
    val stored = if (paginated) rememberPaginatedShelfCounts() else null
    val counts = categories.mapIndexed { index, category ->
        val books = if (stored != null) stored[category.id] else count(category)
        if (index == 0 && firstPageExtra > 0) (books ?: 0) + firstPageExtra else books
    }
    return LibraryToolbarTitle(
        text = libraryTitleText(libraryTitle, labels, selected, categories.singleOrNull()?.isSystemCategory ?: false),
        numberOfManga = counts.getOrNull(selected),
        categories = LibraryCategories(labels, counts, selected) { jump.page = it },
    )
}

/** Title, count, and with more than one category an arrow that opens the list of them. */
@Composable
internal fun TsuzukiLibraryTitle(title: String, count: Int?, categories: LibraryCategories) {
    val tokens = TsuzukiTheme.tokens
    val choosable = categories.labels.size > 1
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .then(
                    if (choosable) {
                        Modifier.tsuzukiClickable(
                            onClickLabel = stringResource(MR.strings.categories),
                            role = Role.DropdownList,
                        ) { expanded = true }
                    } else {
                        Modifier
                    },
                )
                .semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = tokens.case(title),
                modifier = Modifier.weight(1f, fill = false).semantics { contentDescription = title },
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 30.sp, lineHeight = 32.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                // A long category name shrinks before it loses its end.
                autoSize = OneLineAutoSize(min = 20.sp, max = 30.sp),
            )
            if (choosable) {
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(24.dp))
            }
            if (count != null) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.mutedText,
                    maxLines = 1,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(0.dp, 0.dp),
        ) {
            categories.labels.forEachIndexed { index, label ->
                val current = index == categories.selected
                val color = if (current) tokens.accent else MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    text = {
                        Text(
                            tsuzukiMenuLabel(label),
                            color = color,
                            fontWeight = tsuzukiMenuWeight() ?: FontWeight.Normal,
                        )
                    },
                    onClick = {
                        expanded = false
                        categories.onSelect(index)
                    },
                    modifier = Modifier.semantics { selected = current },
                    trailingIcon = categories.counts.getOrNull(index)?.let { items ->
                        {
                            Text(
                                "$items",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (current) tokens.accent else tokens.mutedText,
                            )
                        }
                    },
                )
            }
        }
    }
}

/** The category a sideways swipe of [dragged] px leads to, or null when it is too short or there is none. */
internal fun swipedCategory(selected: Int, count: Int, dragged: Float, threshold: Float): Int? {
    if (abs(dragged) < threshold) return null
    val next = if (dragged < 0) selected + 1 else selected - 1
    return next.takeIf { it in 0 until count }
}

/** Swiping sideways changes category in the anime Library, as the pager does for books. */
@Composable
internal fun Modifier.swipeCategories(selected: Int, count: Int, onSelect: (Int) -> Unit): Modifier {
    if (count < 2) return this
    var dragged by remember { mutableFloatStateOf(0f) }
    val threshold = with(LocalDensity.current) { 64.dp.toPx() }
    return draggable(
        state = rememberDraggableState { dragged += it },
        orientation = Orientation.Horizontal,
        reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
        onDragStarted = { dragged = 0f },
        onDragStopped = { swipedCategory(selected, count, dragged, threshold)?.let(onSelect) },
    )
}
