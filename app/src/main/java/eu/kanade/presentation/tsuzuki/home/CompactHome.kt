package eu.kanade.presentation.tsuzuki.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeBook
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeChapter
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.ui.res.stringResource as androidStringResource

internal fun upNextRows(availableHeight: Dp, rowHeight: Dp): Int =
    (availableHeight / rowHeight).toInt().coerceAtLeast(1)

@Composable
internal fun CompactHome(state: HomeState, actions: HomeActions, bottomPad: Dp, showDate: Boolean) {
    val stack = state.books.take(4)
    var index by rememberSaveable { mutableIntStateOf(0) }
    val active = index.coerceIn(0, stack.lastIndex)
    val book = stack[active]
    val palette = LocalShelfPaletteCover.current
    LaunchedEffect(book.cover) { palette(book.cover) }
    DisposableEffect(palette) { onDispose { palette(null) } }

    val tokens = TsuzukiTheme.tokens
    val density = LocalDensity.current
    var heroHeight by remember { mutableIntStateOf(0) }
    var chapterHeaderHeight by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenHeight = maxHeight
        val wide = maxWidth >= 600.dp
        val stacked = maxWidth < 340.dp || (!wide && density.fontScale >= 1.5f)
        val columns = when {
            maxWidth >= 1000.dp && density.fontScale < 1.5f -> 3
            wide -> 2
            else -> 1
        }
        val coverHeight = if (wide) 216.dp else 164.dp
        val rowHeight = if (density.fontScale >= 1.5f) 64.dp else 48.dp
        val rows = upNextRows(
            screenHeight - bottomPad - with(density) { (heroHeight + chapterHeaderHeight).toDp() } - 20.dp,
            rowHeight,
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = if (wide) 24.dp else 12.dp, end = if (wide) 24.dp else 12.dp, bottom = bottomPad),
        ) {
            Column(
                Modifier.fillMaxWidth().onSizeChanged { heroHeight = it.height }.padding(top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showDate) {
                    if (wide) Header(state, titleSize = 42.sp, showCount = false)
                    Text(
                        tokens.case(todayKicker(state.libraryCount)),
                        style = labelStyle(tokens),
                        color = tokens.mutedText,
                    )
                }
                val cover: @Composable () -> Unit = {
                    if (stack.size == 1) {
                        Cover(
                            book,
                            Modifier.width(coverHeight * 0.68f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { actions.onOpenBook(book) },
                        )
                    } else {
                        Box(Modifier.height(if (wide) 230.dp else 190.dp)) {
                            TsuzukiCoverStack(stack, active) { index = it }
                        }
                    }
                }
                val info: @Composable (Modifier) -> Unit = { modifier ->
                    Column(
                        modifier.heightIn(min = coverHeight),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        PhoneHeroText(book, stack.size, active, Modifier.fillMaxWidth())
                        ResumeTile(book, book.chapterId != null, onClick = { actions.onResume(book) }, compact = true)
                    }
                }
                val heroModifier = Modifier.fillMaxWidth().then(
                    if (wide) {
                        Modifier.clip(RoundedCornerShape(20.dp)).then(tileFill(tokens, hero = false)).padding(16.dp)
                    } else {
                        Modifier
                    },
                )
                if (stacked) {
                    Column(heroModifier, horizontalAlignment = Alignment.CenterHorizontally) {
                        cover()
                        info(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(heroModifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        cover()
                        info(Modifier.weight(1f))
                    }
                }
                if (state.newChapters > 0) {
                    CompactStat(
                        state.newChapters.toString(),
                        stringResource(MR.strings.tsz_new_chapters),
                        actions.onUpdates,
                    )
                }
                if (state.todayMinutes > 0) {
                    CompactStat(
                        "${state.todayMinutes} ${stringResource(MR.strings.tsz_min)}",
                        stringResource(MR.strings.tsz_today),
                        actions.onHistory,
                    )
                }
            }
            if (book.upNext.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).then(tileFill(tokens, hero = false))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().onSizeChanged { chapterHeaderHeight = it.height }.padding(start = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tokens.case(stringResource(MR.strings.tsz_reader_up_next)),
                            style = labelStyle(tokens),
                            color = tokens.mutedText,
                        )
                        TextButton(onClick = { actions.onOpenBook(book) }) {
                            Text(
                                tokens.case(androidStringResource(R.string.tsz_home_all_chapters)),
                                color = tokens.accent,
                            )
                        }
                    }
                    book.upNext.take(rows * columns).chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { chapter ->
                                UpNextChapter(chapter, Modifier.weight(1f), rowHeight) {
                                    actions.onOpenChapter(book, chapter.id)
                                }
                            }
                            repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactStat(value: String, label: String, onClick: () -> Unit) {
    val tokens = TsuzukiTheme.tokens
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(20.dp))
            .then(tileFill(tokens, hero = false)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(value, style = numberStyle(tokens, 24.sp), color = tokens.accent)
        Text(tokens.case(label), style = MaterialTheme.typography.titleSmall, color = tokens.dotOn)
    }
}

@Composable
private fun UpNextChapter(chapter: HomeChapter, modifier: Modifier, rowHeight: Dp, onClick: () -> Unit) {
    val tokens = TsuzukiTheme.tokens
    Row(
        modifier.heightIn(min = rowHeight).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chapter.number.isNotEmpty()) {
            Text(chapter.number, style = numberStyle(tokens, 20.sp), color = tokens.dotOn)
        }
        Text(
            tokens.case(chapter.name),
            style = MaterialTheme.typography.titleSmall,
            color = tokens.dotOn,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
