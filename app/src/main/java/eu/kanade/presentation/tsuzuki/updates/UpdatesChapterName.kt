package eu.kanade.presentation.tsuzuki.updates

import androidx.compose.runtime.Composable
import eu.kanade.presentation.tsuzuki.novel.chapterTitleOrNumber
import tachiyomi.domain.updates.model.UpdatesWithRelations

/** The chapter's name, or "Chapter 12" when its source left it empty. Downloads are still found by the name itself. */
@Composable
internal fun UpdatesWithRelations.shownChapterName(): String = chapterTitleOrNumber(chapterName, chapterNumber)
