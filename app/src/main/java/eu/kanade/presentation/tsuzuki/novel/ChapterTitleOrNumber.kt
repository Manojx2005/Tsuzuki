package eu.kanade.presentation.tsuzuki.novel

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.source.model.SChapter
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR

/**
 * The chapter's [name], or "Chapter 12" when its source left the name empty. For showing only: downloads are found
 * by the name itself. From Tsundoku `26b6ca2e2` (Apache-2.0).
 */
internal fun Context.chapterTitleOrNumber(name: String, chapterNumber: Double): String = name.ifBlank {
    if (chapterNumber < 0) {
        stringResource(TDMR.strings.novel_status_bar_element_chapter)
    } else {
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapterNumber))
    }
}

internal fun Context.titleOrNumber(chapter: SChapter): String =
    chapterTitleOrNumber(chapter.name, chapter.chapter_number.toDouble())

@Composable
internal fun chapterTitleOrNumber(name: String, chapterNumber: Double): String =
    LocalContext.current.chapterTitleOrNumber(name, chapterNumber)
