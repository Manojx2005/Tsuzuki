package eu.kanade.tachiyomi.tsuzuki.backup

import tachiyomi.domain.category.model.Category

/*
 * The type of a category can change after a backup was made. The receiver of these functions is always the list of
 * categories with the name in the backup.
 */

/** The category here that stands for one of [contentType] in the backup: the same type, or one for every book. */
internal fun List<Category>.restoreMatch(contentType: Int): Category? =
    firstOrNull { it.contentType == contentType } ?: firstOrNull { it.contentType == Category.CONTENT_TYPE_ALL }

/**
 * The category a restored book goes into. Never one for the other kind, where nobody would find the book. A book not
 * marked as a novel may still be one (old backups don't say), so it keeps the category the backup names.
 */
internal fun List<Category>.restoreTarget(contentType: Int, isNovel: Boolean): Category? =
    restoreMatch(contentType)?.takeIf { !isNovel || it.accepts(true) } ?: firstOrNull { it.accepts(isNovel) }

private fun Category.accepts(isNovel: Boolean): Boolean = when (contentType) {
    Category.CONTENT_TYPE_NOVEL -> isNovel
    Category.CONTENT_TYPE_MANGA -> !isNovel
    else -> true
}
