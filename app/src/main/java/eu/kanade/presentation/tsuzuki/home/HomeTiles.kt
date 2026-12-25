package eu.kanade.presentation.tsuzuki.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.TsuzukiProgressBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTokens
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.presentation.theme.tsuzuki.tsuzukiPress
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeBook
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.api.get
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

@Composable
internal fun booksCount(count: Int) = pluralStringResource(MR.plurals.tsz_books_count, count, count)

@Composable
internal fun Header(state: HomeState, titleSize: TextUnit = 60.sp) {
    val t = TsuzukiTheme.tokens
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(t.case(greeting()), style = displayStyle(titleSize), color = Color.White)
        Text(
            t.case(booksCount(state.libraryCount)),
            style = bodyStyle(13.sp, FontWeight.SemiBold),
            color = muted(t),
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

/** The big stringResource(MR.strings.tsz_continue) tile. Colour: accent fill with book-coloured text. Dot: dark tile, red play. */
@Composable
internal fun HeroTile(
    book: HomeBook,
    canResume: Boolean,
    modifier: Modifier,
    coverWidth: Dp,
    titleSize: TextUnit,
    onClick: () -> Unit,
) {
    val t = TsuzukiTheme.tokens
    val ink = if (t.isDot) Color.White else t.onAccent
    val heroPress = androidx.compose.runtime.remember {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    Row(
        Modifier.tsuzukiPress(heroPress).then(modifier)
            .clip(RoundedCornerShape(24.dp))
            .then(tileFill(t, hero = true))
            .clickable(
                interactionSource = heroPress,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClickLabel = stringResource(MR.strings.tsz_resume),
                onClick = onClick,
            )
            .padding(22.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Cover(book, Modifier.width(coverWidth).rotate(-3f))
        Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                t.case(
                    if (canResume) {
                        stringResource(
                            MR.strings.tsz_continue,
                        )
                    } else {
                        stringResource(MR.strings.tsz_start_reading)
                    },
                ),
                style = labelStyle(t),
                color = ink.copy(alpha = 0.75f),
            )
            Text(
                t.case(book.title),
                style = displayStyle(titleSize),
                color = ink,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            book.chapterLabel?.let {
                Text(t.case(it), style = bodyStyle(15.sp, FontWeight.SemiBold), color = ink.copy(alpha = 0.8f))
            }
            if (book.unread > 0) UnreadChip(book.unread, onHero = true)
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    book.progress?.let {
                        TsuzukiProgressBar(
                            progress = it,
                            dots = 20,
                            fill = if (t.isDot) Color.Unspecified else t.onAccent,
                            track = if (t.isDot) Color.Unspecified else t.onAccent.copy(alpha = 0.18f),
                        )
                    }
                }
                PlayDisc(size = 60.dp)
            }
        }
    }
}

@Composable
internal fun ResumeTile(book: HomeBook, canResume: Boolean, onClick: () -> Unit) {
    val t = TsuzukiTheme.tokens
    val ink = if (t.isDot) Color.White else t.onAccent
    val press = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier
            .tsuzukiPress(press)
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .clip(RoundedCornerShape(24.dp))
            .then(tileFill(t, hero = true))
            .clickable(
                interactionSource = press,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(start = 14.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PlayDisc(size = 52.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val pct = book.progress?.let { " · ${(it * 100).toInt()}%" }.orEmpty()
            Text(
                t.case(
                    (if (canResume) stringResource(MR.strings.tsz_resume) else stringResource(MR.strings.tsz_start)) +
                        pct,
                ),
                style = if (t.isDot) {
                    bodyStyle(
                        14.sp,
                        FontWeight.Bold,
                    ).copy(letterSpacing = 1.sp)
                } else {
                    bodyStyle(17.sp, FontWeight.ExtraBold)
                },
                color = ink,
            )
            book.progress?.let {
                TsuzukiProgressBar(
                    progress = it,
                    dots = 18,
                    fill = if (t.isDot) Color.Unspecified else t.onAccent,
                    track = if (t.isDot) Color.Unspecified else t.onAccent.copy(alpha = 0.18f),
                )
            }
        }
    }
}

@Composable
internal fun StatTile(
    label: String,
    value: String,
    unit: String?,
    modifier: Modifier,
    accentValue: Boolean = false,
    bigSize: TextUnit = 40.sp,
    onClick: () -> Unit,
) {
    val t = TsuzukiTheme.tokens
    val press = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        Modifier.tsuzukiPress(press).then(modifier)
            .clip(RoundedCornerShape(24.dp))
            .then(tileFill(t, hero = false))
            .clickable(
                interactionSource = press,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(16.dp),
    ) {
        Text(t.case(label), style = labelStyle(t), color = muted(t))
        Spacer(Modifier.weight(1f))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(value, style = numberStyle(t, bigSize), color = if (accentValue) t.accent else Color.White)
            unit?.let {
                Text(
                    t.case(it),
                    style = bodyStyle(13.sp, FontWeight.Bold),
                    color = muted(t),
                    modifier = Modifier.align(Alignment.Bottom).padding(bottom = 6.dp),
                )
            }
        }
    }
}

@Composable
internal fun ActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    sub: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val t = TsuzukiTheme.tokens
    val press = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        Modifier.tsuzukiPress(press).then(modifier)
            .heightIn(min = 132.dp)
            .clip(RoundedCornerShape(24.dp))
            .then(tileFill(t, hero = false))
            .clickable(
                interactionSource = press,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.weight(1f))
        Text(t.case(title), style = bodyStyle(15.sp, FontWeight.ExtraBold), color = Color.White)
        Text(t.case(sub), style = bodyStyle(12.sp, FontWeight.Medium), color = muted(t))
    }
}

@Composable
internal fun ShelfSection(
    state: HomeState,
    actions: HomeActions,
    columns: Int,
    @Suppress("UNUSED_PARAMETER") coverHeight: Dp?,
    modifier: Modifier = Modifier,
    selectedId: Long? = null,
    onSelect: ((HomeBook) -> Unit)? = null,
) {
    val t = TsuzukiTheme.tokens
    val shelf = state.shelf
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                t.case(stringResource(MR.strings.tsz_shelf, shelf.size)),
                style = labelStyle(t),
                color = muted(t),
            )
            Text(
                t.case(stringResource(MR.strings.tsz_all_books)),
                style = bodyStyle(13.sp, FontWeight.ExtraBold),
                color = t.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .tsuzukiClickable(role = Role.Button, onClick = actions.onAllBooks)
                    .padding(vertical = 12.dp, horizontal = 4.dp),
            )
        }
        shelf.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { book ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (book.mangaId == selectedId) {
                                    Modifier.border(3.dp, t.accent, RoundedCornerShape(8.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .tsuzukiClickable(role = Role.Button) {
                                if (onSelect != null) onSelect(book) else actions.onOpenBook(book)
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box {
                            Cover(
                                book,
                                Modifier.fillMaxWidth(),
                            )
                            if (book.unread > 0) {
                                UnreadChip(book.unread, Modifier.align(Alignment.TopEnd).padding(6.dp), compact = true)
                            }
                        }
                        Text(
                            t.case(book.title),
                            style = bodyStyle(13.sp, FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        book.progress?.let { TsuzukiProgressBar(it, dots = 12, thickness = 4.dp) }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun Cover(book: HomeBook, modifier: Modifier) {
    val t = TsuzukiTheme.tokens
    MangaCover.Book(
        data = book.cover,
        generatedTitle = book.title,
        modifier = modifier,
        contentDescription = book.title,
        shape = RoundedCornerShape(8.dp),
        colorFilter = eu.kanade.presentation.theme.tsuzuki.tsuzukiCoverFilter(),
    )
}

@Composable
private fun PlayDisc(size: Dp) {
    val t = TsuzukiTheme.tokens
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (t.isDot) t.accent else t.background.orIfUnspecified(Color.Black)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = if (t.isDot) Color.White else t.accent,
            modifier = Modifier.size(size * 0.42f),
        )
    }
}

@Composable
internal fun UnreadChip(count: Int, modifier: Modifier = Modifier, onHero: Boolean = false, compact: Boolean = false) {
    val t = TsuzukiTheme.tokens
    val bg = when {
        t.isDot -> t.accent
        onHero -> t.onAccent
        else -> t.accent
    }
    val fg = when {
        t.isDot -> Color.White
        onHero -> t.accent
        else -> t.onAccent
    }
    Text(
        text = if (compact) count.toString() else t.case(stringResource(MR.strings.tsz_home_new_count, count)),
        style = bodyStyle(12.sp, FontWeight.ExtraBold),
        color = fg,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = 4.dp),
    )
}

@Composable
internal fun Pip(selected: Boolean) {
    val t = TsuzukiTheme.tokens
    if (t.isDot) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(if (selected) t.accent else Color(0xFF3A3A3A)))
    } else {
        Box(
            Modifier
                .size(width = if (selected) 22.dp else 8.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) Color.White else Color.White.copy(alpha = 0.35f)),
        )
    }
}

@Composable
internal fun IconCircle(onClick: () -> Unit, content: @Composable () -> Unit) {
    val t = TsuzukiTheme.tokens
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .then(
                if (t.isDot) {
                    Modifier.border(
                        BorderStroke(1.dp, Color(0xFF2A2A2A)),
                        CircleShape,
                    )
                } else {
                    Modifier.background(Color.Black.copy(alpha = 0.25f))
                },
            )
            .tsuzukiClickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// ---------------------------------------------------------------- style helpers

internal fun tileFill(t: TsuzukiTokens, hero: Boolean): Modifier = when {
    t.isDot ->
        Modifier
            .background(t.tile)
            .border(1.dp, t.tileBorder ?: Color(0xFF262626), RoundedCornerShape(24.dp))
    hero -> Modifier.background(t.accent)
    else -> Modifier.background(t.tile)
}

internal fun muted(t: TsuzukiTokens, alpha: Float = 0.72f) = if (t.isDot) {
    Color(
        0xFF8A8A8A,
    )
} else {
    Color.White.copy(alpha = alpha)
}

internal fun Color.orIfUnspecified(other: Color) = if (this == Color.Unspecified) other else this

@Composable
internal fun displayStyle(size: TextUnit): TextStyle =
    MaterialTheme.typography.displayMedium.copy(fontSize = size, lineHeight = size * 0.98f, letterSpacing = 0.sp)

@Composable
internal fun bodyStyle(size: TextUnit, weight: FontWeight): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = size, fontWeight = weight)

@Composable
internal fun labelStyle(t: TsuzukiTokens): TextStyle = if (t.isDot) {
    MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.2.sp)
} else {
    MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.8.sp,
    )
}

/** Dot uses the dot-matrix display face for numbers; Colour uses heavy Manrope. */
@Composable
internal fun numberStyle(t: TsuzukiTokens, size: TextUnit): TextStyle = if (t.isDot) {
    MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size, letterSpacing = (-1).sp)
} else {
    MaterialTheme.typography.titleLarge.copy(
        fontSize = size,
        lineHeight = size,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.5).sp,
    )
}

@Composable
private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> stringResource(MR.strings.tsz_greeting_morning)
    in 12..16 -> stringResource(MR.strings.tsz_greeting_afternoon)
    else -> stringResource(MR.strings.tsz_greeting_night)
}

@Composable
internal fun today(): String {
    val locale = LocalConfiguration.current.locales[0]
    fun format(skeleton: String) =
        SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date())
    // "sex., 25 de dez." has no room beside the Read / Watch switch, so such a language goes without the weekday.
    return format("EEEdMMM").takeIf { it.length <= TODAY_MAX_LENGTH } ?: format("dMMM")
}

private const val TODAY_MAX_LENGTH = 13
