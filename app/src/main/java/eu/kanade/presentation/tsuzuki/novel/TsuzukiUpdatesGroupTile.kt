package eu.kanade.presentation.tsuzuki.novel

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.presentation.tsuzuki.updates.TsuzukiUpdateGroupTile
import eu.kanade.presentation.tsuzuki.updates.shownChapterName
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.updates.UpdatesNovelGroup
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Board "Updates": one book's new chapters as a tile. Cover, title, "N new · latest chapter", and a status pill:
 * NEW (accent) while any are unread, SAVED (outline) once every chapter is downloaded.
 */
@Composable
fun TsuzukiUpdatesGroupTile(group: UpdatesNovelGroup, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val latest = group.chapters.maxByOrNull { it.update.dateFetch }?.update?.shownChapterName()
    TsuzukiUpdateGroupTile(
        title = group.mangaTitle,
        subtitle = listOfNotNull(stringResource(MR.strings.tsz_updates_new_count, group.chapterCount), latest)
            .joinToString(" · "),
        cover = group.coverUrl,
        hasNew = group.hasUnreadChapters,
        saved = group.chapters.isNotEmpty() &&
            group.chapters.all { it.downloadStateProvider() == Download.State.DOWNLOADED },
        onClick = onClick,
        modifier = modifier,
    )
}
