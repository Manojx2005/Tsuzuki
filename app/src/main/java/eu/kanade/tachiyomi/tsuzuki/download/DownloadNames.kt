package eu.kanade.tachiyomi.tsuzuki.download

import eu.kanade.tachiyomi.data.download.model.Download
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga

/** The names a download is saved and found by. */
internal data class DownloadNames(
    val mangaTitle: String,
    val chapterName: String,
    val chapterScanlator: String?,
    val chapterUrl: String,
)

/**
 * A chapter can wait in the queue for hours while an update renames it or its book. The app looks for the download
 * under the names of now, so it has to be saved under them and not under those from when it was queued.
 */
internal fun Download.currentNames(manga: Manga?, chapter: Chapter?) = DownloadNames(
    mangaTitle = manga?.title ?: mangaTitle,
    chapterName = if (chapter != null) chapter.name else chapterName,
    chapterScanlator = if (chapter != null) chapter.scanlator else chapterScanlator,
    chapterUrl = if (chapter != null) chapter.url else chapterUrl,
)
