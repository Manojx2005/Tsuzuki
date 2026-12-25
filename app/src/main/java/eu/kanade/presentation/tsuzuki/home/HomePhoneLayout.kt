package eu.kanade.presentation.tsuzuki.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.WholeWordAutoSize
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeBook
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun PhoneHome(state: HomeState, actions: HomeActions, bottomPad: Dp) {
    val t = TsuzukiTheme.tokens
    if (state.books.isEmpty()) return
    var stackIndex by rememberSaveable { mutableIntStateOf(0) }
    val stack = state.books.take(4)
    val current = stack[stackIndex.coerceIn(0, stack.lastIndex)]
    val paletteCover = LocalShelfPaletteCover.current
    LaunchedEffect(current.cover) { paletteCover(current.cover) }
    DisposableEffect(paletteCover) { onDispose { paletteCover(null) } }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(bottom = bottomPad),
    ) {
        val activeIndex = stackIndex.coerceIn(0, stack.lastIndex)
        val stacked = LocalDensity.current.fontScale >= 1.5f
        val heroModifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)
        val cover: @Composable () -> Unit = {
            Box(Modifier.height(236.dp)) {
                TsuzukiCoverStack(stack, activeIndex) { stackIndex = it }
            }
        }
        if (stacked) {
            Column(heroModifier, horizontalAlignment = Alignment.CenterHorizontally) {
                cover()
                PhoneHeroText(current, stack.size, activeIndex, Modifier.fillMaxWidth())
            }
        } else {
            Row(heroModifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                cover()
                PhoneHeroText(current, stack.size, activeIndex, Modifier.weight(1f).heightIn(min = 236.dp))
            }
        }

        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ResumeTile(current, state.fromHistory, onClick = { actions.onResume(current) })
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(),
                maxItemsInEachRow = if (stacked) 1 else 2,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatTile(
                    stringResource(MR.strings.tsz_new_chapters),
                    state.newChapters.toString(),
                    null,
                    Modifier.weight(1f).fillMaxRowHeight().heightIn(min = 100.dp),
                    accentValue =
                    t.isDot && state.newChapters > 0,
                    onClick = actions.onUpdates,
                )
                StatTile(
                    stringResource(MR.strings.tsz_today),
                    state.todayMinutes.toString(),
                    stringResource(MR.strings.tsz_min),
                    Modifier.weight(1f).fillMaxRowHeight().heightIn(min = 100.dp),
                    onClick = actions.onHistory,
                )
            }
        }
        ShelfSection(
            state,
            actions,
            columns = 3,
            coverHeight = null,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
        )
    }
}

@Composable
private fun PhoneHeroText(book: HomeBook, count: Int, activeIndex: Int, modifier: Modifier) {
    val t = TsuzukiTheme.tokens
    Column(modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (count > 1) {
            // A11Y1: the dots are drawn state only; TalkBack hears "page n of m" once for the row.
            val position = stringResource(MR.strings.tsz_a11y_page_of, activeIndex + 1, count)
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.clearAndSetSemantics { contentDescription = position },
            ) {
                repeat(count) { Pip(selected = it == activeIndex) }
            }
        }
        Text(
            t.case(book.title),
            style = displayStyle(30.sp).copy(lineHeight = 0.98.em),
            color = Color.White,
            autoSize = WholeWordAutoSize(min = 16.sp, max = 30.sp),
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        book.chapterLabel?.let {
            Text(
                t.case(it),
                style = bodyStyle(13.sp, FontWeight.SemiBold),
                color = muted(t, 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (book.unread > 0) UnreadChip(book.unread)
        if (count > 1) {
            Text(
                t.case(stringResource(MR.strings.tsz_switch_stack)),
                style = bodyStyle(12.sp, FontWeight.SemiBold),
                color = muted(t),
            )
        }
    }
}
