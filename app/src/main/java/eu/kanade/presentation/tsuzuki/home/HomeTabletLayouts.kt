package eu.kanade.presentation.tsuzuki.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.tachiyomi.ui.tsuzuki.home.ChapterStatus
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeBook
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun TabletPortraitHome(state: HomeState, actions: HomeActions) {
    val t = TsuzukiTheme.tokens
    val hero = state.hero ?: return
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 28.dp, end = 28.dp, top = 32.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header(state)
        HeroTile(
            hero,
            state.fromHistory,
            Modifier.fillMaxWidth().height(
                330.dp,
            ),
            coverWidth = 190.dp,
            titleSize = 44.sp,
            onClick = {
                actions.onResume(hero)
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                stringResource(MR.strings.tsz_new),
                state.newChapters.toString(),
                null,
                Modifier.weight(1f).heightIn(min = 130.dp),
                accentValue =
                state.newChapters > 0,
                bigSize = 50.sp,
                onClick = actions.onUpdates,
            )
            StatTile(
                stringResource(MR.strings.tsz_today),
                state.todayMinutes.toString(),
                stringResource(MR.strings.tsz_min),
                Modifier.weight(1f).heightIn(min = 130.dp),
                bigSize = 40.sp,
                onClick = actions.onHistory,
            )
            StatTile(
                stringResource(MR.strings.tsz_library),
                state.libraryCount.toString(),
                stringResource(MR.strings.tsz_books_unit),
                Modifier.weight(1f).heightIn(min = 130.dp),
                bigSize = 40.sp,
                onClick = actions.onAllBooks,
            )
        }
        ShelfSection(state, actions, columns = 4, coverHeight = null, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
internal fun TabletLandscapeHome(state: HomeState, actions: HomeActions) {
    val hero = state.hero ?: return
    // The details pane shows the selected book; tapping a shelf cover selects it.
    var selectedId by rememberSaveable { mutableLongStateOf(hero.mangaId) }
    val selected = state.books.firstOrNull { it.mangaId == selectedId } ?: hero
    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header(state, titleSize = 52.sp)
            Row(Modifier.height(280.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // The details pane takes 360 dp here, so the hero gets more of the row than on the board.
                HeroTile(
                    hero,
                    state.fromHistory,
                    Modifier.weight(
                        2.2f,
                    ).fillMaxSize(),
                    coverWidth = 120.dp,
                    titleSize = 30.sp,
                    onClick = {
                        actions.onResume(hero)
                    },
                )
                Column(Modifier.weight(1.6f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.weight(150f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            stringResource(MR.strings.tsz_new),
                            state.newChapters.toString(),
                            null,
                            Modifier.weight(1f).fillMaxSize(),
                            accentValue =
                            state.newChapters > 0,
                            bigSize = 44.sp,
                            onClick = actions.onUpdates,
                        )
                        StatTile(
                            stringResource(MR.strings.tsz_library),
                            state.libraryCount.toString(),
                            stringResource(MR.strings.tsz_books_unit),
                            Modifier.weight(1f).fillMaxSize(),
                            bigSize = 44.sp,
                            onClick = actions.onAllBooks,
                        )
                    }
                    Row(Modifier.weight(120f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            stringResource(MR.strings.tsz_today),
                            state.todayMinutes.toString(),
                            stringResource(MR.strings.tsz_min),
                            Modifier.weight(1f).fillMaxSize(),
                            bigSize = 34.sp,
                            onClick = actions.onHistory,
                        )
                        StatTile(
                            stringResource(MR.strings.tsz_history),
                            state.books.size.toString(),
                            stringResource(MR.strings.tsz_recent),
                            Modifier.weight(1f).fillMaxSize(),
                            bigSize = 34.sp,
                            onClick = actions.onHistory,
                        )
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                ShelfSection(
                    state,
                    actions,
                    columns = if (maxWidth >= 670.dp) 6 else 5,
                    coverHeight = null,
                    selectedId = selectedId,
                    onSelect = { selectedId = it.mangaId },
                )
            }
        }
        DetailsPane(selected, actions)
    }
}

/** Right-hand pane on wide screens (board TabletLibrary): the selected book and its latest chapters. */
@Composable
private fun DetailsPane(book: HomeBook, actions: HomeActions) {
    val t = TsuzukiTheme.tokens
    val canResume = book.chapterId != null
    Column(
        Modifier
            .width(360.dp)
            .fillMaxHeight()
            .then(
                if (t.isDot) {
                    Modifier
                        .background(Color(0xFF070707))
                        .drawBehind { drawLine(Color(0xFF262626), Offset.Zero, Offset(0f, size.height), 1.dp.toPx()) }
                } else {
                    Modifier.background(Color.Black.copy(alpha = 0.18f))
                },
            )
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
            Cover(book, Modifier.width(112.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    t.case(book.title),
                    style = displayStyle(28.sp),
                    color = Color.White,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                book.meta?.let { Text(t.case(it), style = bodyStyle(12.sp, FontWeight.SemiBold), color = muted(t)) }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(t.accent)
                .tsuzukiClickable(role = Role.Button) {
                    if (canResume) actions.onResume(book) else actions.onOpenBook(book)
                },
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = t.onAccent, modifier = Modifier.size(18.dp))
            Text(
                t.case(if (canResume) stringResource(MR.strings.tsz_resume) else stringResource(MR.strings.tsz_open)),
                style = bodyStyle(15.sp, FontWeight.ExtraBold),
                color = t.onAccent,
            )
        }
        Text(
            t.case(stringResource(MR.strings.tsz_chapters)),
            style = labelStyle(t),
            color = muted(t),
            modifier = Modifier.padding(top = 6.dp),
        )
        if (book.recentChapters.isEmpty()) {
            Text(
                t.case(stringResource(MR.strings.tsz_load_chapters)),
                style = bodyStyle(13.sp, FontWeight.Medium),
                color = muted(t),
            )
        }
        book.recentChapters.forEach { ch ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .then(tileFill(t, hero = false))
                    .tsuzukiClickable(role = Role.Button) { actions.onOpenChapter(book, ch.id) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(ch.number, style = numberStyle(t, 16.sp), color = Color.White, modifier = Modifier.width(40.dp))
                Text(
                    t.case(ch.name),
                    style = bodyStyle(13.sp, FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val (label, color) = when (ch.status) {
                    ChapterStatus.NEW -> stringResource(MR.strings.tsz_new) to t.accent
                    ChapterStatus.IN_PROGRESS -> stringResource(MR.strings.tsz_reading) to Color.White
                    ChapterStatus.READ -> stringResource(MR.strings.tsz_read_state) to muted(t)
                    ChapterStatus.UNREAD -> "" to muted(t)
                }
                if (label.isNotEmpty()) Text(t.case(label), style = bodyStyle(11.sp, FontWeight.Bold), color = color)
            }
        }
    }
}
