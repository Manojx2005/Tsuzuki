package eu.kanade.presentation.tsuzuki.library

import eu.kanade.tachiyomi.ui.library.LibraryItem
import tachiyomi.domain.category.model.Category

/** Stands for all categories while the library is searched, so their matches are on one page. Never stored. */
private const val ALL_MATCHES_ID = -100L

internal val Category.isAllMatches: Boolean get() = id == ALL_MATCHES_ID

internal fun List<Category>.shown(showSystemCategory: Boolean): List<Category> =
    if (showSystemCategory) this else filterNot(Category::isSystemCategory)

/** The matches of a search in one group, each book once, sorted and named like the [open] category. */
internal fun List<LibraryItem>.groupAllMatches(
    categories: List<Category>,
    showSystemCategory: Boolean,
    open: Category?,
): Map<Category, List<Long>> {
    val shown = categories.shown(showSystemCategory)
    val like = open ?: shown.firstOrNull() ?: return emptyMap()
    val ids = shown.mapTo(HashSet()) { it.id }
    val matches = filter { item -> item.libraryManga.categories.any(ids::contains) }.map { it.id }
    return mapOf(like.copy(id = ALL_MATCHES_ID) to matches)
}

internal fun List<LibraryItem>.groupLibraryItems(
    categories: List<Category>,
    showSystemCategory: Boolean,
): Map<Category, List<Long>> {
    val visibleCategories = categories.shown(showSystemCategory)
    if (visibleCategories.isEmpty()) return emptyMap()

    val visibleCategoryById = HashMap<Long, Category>(visibleCategories.size * 2)
    val groupedItems = LinkedHashMap<Category, MutableList<Long>>(visibleCategories.size)
    for (category in visibleCategories) {
        visibleCategoryById[category.id] = category
        groupedItems[category] = mutableListOf()
    }

    for (item in this) {
        for (categoryId in item.libraryManga.categories) {
            val category = visibleCategoryById[categoryId] ?: continue
            groupedItems[category]?.add(item.id)
        }
    }

    return groupedItems
}
