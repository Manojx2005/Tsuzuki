package eu.kanade.tachiyomi.tsuzuki.library

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category

/** The shelves that can hold a book of this kind: those for everything and those for its own kind. */
internal fun List<Category>.forBook(isNovel: Boolean): List<Category> {
    val kind = if (isNovel) Category.CONTENT_TYPE_NOVEL else Category.CONTENT_TYPE_MANGA
    return filter { it.contentType == Category.CONTENT_TYPE_ALL || it.contentType == kind }
}

/** The shelves someone made, again after each change, so an open source offers new ones and drops deleted ones. */
internal fun GetCategories.userShelves(): Flow<List<Category>> =
    subscribe().map { shelves -> shelves.filterNot { it.isSystemCategory } }
