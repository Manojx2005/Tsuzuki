package eu.kanade.tachiyomi.tsuzuki.library

import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.repository.MangaRepository

/** Stands for the chapters without a translator group among a book's groups, as in Mihon and its backups. */
const val NO_CHAPTER_GROUP = ""

/**
 * The groups a person can hide in a book, "no group" last. That one is only a choice beside named groups, because
 * hiding it in a book without any would empty the list, or while it is hidden, so it can be shown again.
 */
fun chapterGroupChoices(available: Set<String>, excluded: Set<String>): List<String> {
    val named = (available - NO_CHAPTER_GROUP).sortedWith(String.CASE_INSENSITIVE_ORDER)
    val offerNoGroup = NO_CHAPTER_GROUP in excluded || (NO_CHAPTER_GROUP in available && named.isNotEmpty())
    return if (offerNoGroup) named + NO_CHAPTER_GROUP else named
}

/** Counts the book again, in the database and in the open Library, after its hidden groups changed. */
suspend fun GetLibraryManga.recountChapters(mangaId: Long, repository: MangaRepository) {
    repository.refreshLibraryCacheForManga(mangaId)
    repository.invalidateLibraryCache()
    val book = repository.getLibraryMangaById(mangaId) ?: return
    applyChapterUpdates(mangaId, book.totalChapters, book.readCount, book.bookmarkCount, book.lastRead)
}
