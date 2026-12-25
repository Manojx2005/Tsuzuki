package eu.kanade.presentation.tsuzuki.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.library.components.DownloadsBadge
import eu.kanade.presentation.library.components.LanguageBadge
import eu.kanade.presentation.library.components.UnreadBadge
import eu.kanade.presentation.library.components.globalSearchItem
import eu.kanade.presentation.library.components.loadMoreSentinel
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.tsuzuki.TsuzukiProgressBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.presentation.tsuzuki.anime.AnimeLibrarySelection
import eu.kanade.presentation.tsuzuki.anime.allPageAnimeSection
import eu.kanade.presentation.tsuzuki.anime.rememberAnimeLibraryBadges
import eu.kanade.presentation.tsuzuki.selection.TsuzukiSelectedCover
import eu.kanade.tachiyomi.ui.library.LibraryItem
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.BadgeGroup
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel

/** Board LibraryMixed, with the stock click, range-selection, resume and paging callbacks. */
@Composable
internal fun TsuzukiMixedLibraryGrid(
    items: List<LibraryItem>,
    columns: Int,
    showTitle: Boolean,
    contentPadding: PaddingValues,
    selection: Set<Long>,
    onClick: (LibraryManga) -> Unit,
    onLongClick: (LibraryManga) -> Unit,
    onContinueReading: ((LibraryManga) -> Unit)?,
    searchQuery: String?,
    onGlobalSearch: () -> Unit,
    onLoadMore: (() -> Unit)?,
    loadMoreKey: Long,
    titleMaxLines: Int,
    // AY-INT item 1: the anime section, on the first shelf page of All only (see [rememberAllPageAnime]).
    anime: List<Anime> = emptyList(),
    animeSelection: AnimeLibrarySelection? = null,
) {
    val selecting = selection.isNotEmpty() || animeSelection?.ids?.isNotEmpty() == true
    val animeTitle = stringResource(MR.strings.tsz_anime_media)
    val animeBadges = if (anime.isNotEmpty()) rememberAnimeLibraryBadges() else null
    FastScrollLazyVerticalGrid(
        columns = if (columns == 0) GridCells.Adaptive(100.dp) else GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding + PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        globalSearchItem(searchQuery, onGlobalSearch)
        items(items = items, key = { it.libraryManga.manga.id }, contentType = { "tsuzuki_mixed_book" }) { item ->
            val book = item.libraryManga
            val manga = book.manga
            val tokens = TsuzukiTheme.tokens
            val shape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .clip(shape)
                    // Board Q9Selection: selected books keep full strength with an accent ring + check;
                    // the others dim while a selection is active.
                    .alpha(if (selecting && manga.id !in selection) 0.55f else 1f)
                    .tsuzukiClickable(
                        role = Role.Button,
                        onClick = { onClick(book) },
                        onLongClick = { onLongClick(book) },
                    ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(160.dp)) {
                    val badges = item.badges
                    MangaCover.Book(
                        data = MangaCoverModel(
                            mangaId = manga.id,
                            sourceId = manga.source,
                            isMangaFavorite = manga.favorite,
                            url = manga.thumbnailUrl,
                            lastModified = manga.coverLastModified,
                            title = manga.title,
                        ),
                        modifier = Modifier.fillMaxSize(),
                        shape = shape,
                    )
                    Text(
                        text = if (manga.isNovel) "LN" else stringResource(TDMR.strings.label_manga).uppercase(),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .heightIn(min = 20.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (manga.isNovel) tokens.accent else tokens.background.copy(alpha = 0.9f))
                            .then(
                                if (manga.isNovel) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        1.dp,
                                        tokens.dotOn.copy(alpha = 0.4f),
                                        RoundedCornerShape(5.dp),
                                    )
                                },
                            )
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        color = if (manga.isNovel) tokens.onAccent else tokens.dotOn,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                    if (manga.id !in selection) {
                        BadgeGroup(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                            UnreadBadge(badges.unreadCount)
                        }
                    }
                    Row(
                        modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        DownloadsBadge(badges.downloadCount)
                        LanguageBadge(badges.isLocal, badges.sourceLanguage)
                    }
                    if (animeSelection?.ids.isNullOrEmpty() && onContinueReading != null && item.unreadCount > 0) {
                        FilledIconButton(
                            onClick = { onContinueReading(book) },
                            modifier = Modifier.align(Alignment.BottomEnd),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = tokens.accent,
                                contentColor = tokens.onAccent,
                            ),
                        ) {
                            Icon(Icons.Filled.PlayArrow, stringResource(MR.strings.action_resume))
                        }
                    }
                    if (manga.id in selection) TsuzukiSelectedCover()
                }
                if (book.totalChapters > 0) {
                    TsuzukiProgressBar(
                        progress = book.readCount.toFloat() / book.totalChapters,
                        thickness = 4.dp,
                        dots = 12,
                    )
                }
                if (showTitle) {
                    Text(
                        text = tokens.case(manga.title),
                        modifier = Modifier.padding(horizontal = 2.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 12.sp,
                        maxLines = titleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (animeBadges != null) allPageAnimeSection(anime, animeTitle, animeSelection, selecting, animeBadges)
        loadMoreSentinel(loadMoreKey, onLoadMore)
    }
}
