package eu.kanade.presentation.theme.tsuzuki

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.DropdownMenu
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Selectable pill (boards "LibraryList", "Updates"): 48 dp, fully rounded; the selected one takes
 * the accent, the rest sit on a tile (with the tile border in Dot). Optional count after the label.
 */
@Composable
fun TsuzukiPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    role: Role = Role.Tab,
    minHeight: Dp = 48.dp,
    horizontalPadding: Dp = 14.dp,
    labelStyle: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val t = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(percent = 50)
    val ink = if (selected) t.onAccent else MaterialTheme.colorScheme.onSurface
    val press = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier.tsuzukiPress(press).then(modifier)
            // A pill inside a horizontally scrolling row gets an unbounded width, and Row then gives the weighted
            // label none (empty pills in anime global search, owner 2026-11-23). Bound it to its natural width;
            // a narrower parent still caps it, so the label keeps its ellipsis.
            .width(IntrinsicSize.Max)
            .heightIn(min = minHeight)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(t.accent)
                } else {
                    Modifier
                        .background(t.tile)
                        .then(t.tileBorder?.let { Modifier.border(1.dp, it, shape) } ?: Modifier)
                },
            )
            .selectable(
                selected = selected,
                interactionSource = press,
                indication = androidx.compose.material3.ripple(),
                role = role,
                onClick = onClick,
            )
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = if (t.isDot) text.uppercase() else text,
            color = ink,
            style = labelStyle,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            // A11Y1: Dot draws capitals; TalkBack reads the label as written ("NEW" is not spelled out).
            modifier = Modifier.weight(1f, fill = false).semantics { contentDescription = text },
        )
        count?.let {
            Text(text = "$it", color = ink.copy(alpha = 0.72f), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Keep the active item visible when a long shelf or filter list needs overflow. */
internal fun visiblePillIndices(size: Int, selected: Int): List<Int> {
    if (size <= 6) return (0 until size).toList()
    return if (selected in 5 until size) (0..3).toList() + selected else (0..4).toList()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TsuzukiPillRow(
    labels: List<String>,
    selected: Int,
    onClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    counts: List<Int?> = emptyList(),
) {
    val visible = visiblePillIndices(labels.size, selected)
    var more by remember { mutableStateOf(false) }
    FlowRow(
        modifier = modifier.fillMaxWidth().selectableGroup().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        visible.forEach { index ->
            TsuzukiPill(
                text = labels[index],
                selected = index == selected,
                onClick = { onClick(index) },
                count = counts.getOrNull(index),
            )
        }
        if (visible.size < labels.size) {
            Box {
                TsuzukiPill(stringResource(MR.strings.label_more), false, { more = true }, role = Role.Button)
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    labels.indices.filterNot(visible::contains).forEach { index ->
                        val label = labels[index]
                        val count = counts.getOrNull(index)
                        TsuzukiMenuItem(if (count == null) label else "$label ($count)", onClick = {
                            more = false
                            onClick(index)
                        })
                    }
                }
            }
        }
    }
}

/** [TsuzukiPillRow] on one short line that slides sideways, for screens where a wrapping row takes too much height. */
@Composable
fun TsuzukiPillStrip(
    labels: List<String>,
    selected: Int,
    onClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    counts: List<Int?> = emptyList(),
) {
    val state = rememberLazyListState(selected.coerceAtLeast(0))
    LaunchedEffect(selected) {
        val visible = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == selected }
        val whole = visible != null && visible.offset >= state.layoutInfo.viewportStartOffset &&
            visible.offset + visible.size <= state.layoutInfo.viewportEndOffset
        if (!whole && selected >= 0) state.animateScrollToItem(selected)
    }
    LazyRow(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(labels) { index, label ->
            TsuzukiPill(
                text = label,
                selected = index == selected,
                onClick = { onClick(index) },
                count = counts.getOrNull(index),
                minHeight = 40.dp,
            )
        }
    }
}

/** Small uppercase label above a group of tiles (Browse, Settings, History, Updates boards). */
@Composable
fun TsuzukiSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
) {
    Text(
        text = text.uppercase(),
        // A11Y1: a heading for TalkBack's heading navigation, read as written rather than in capitals.
        modifier = modifier.padding(contentPadding).semantics {
            heading()
            contentDescription = text
        },
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
