package eu.kanade.tachiyomi.tsuzuki.backup

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.model.Category.Companion.CONTENT_TYPE_ALL
import tachiyomi.domain.category.model.Category.Companion.CONTENT_TYPE_MANGA
import tachiyomi.domain.category.model.Category.Companion.CONTENT_TYPE_NOVEL

class RestoredCategoryTest {

    private fun category(id: Long, contentType: Int) =
        Category(id = id, name = "Reading", order = id, flags = 0, contentType = contentType)

    @Test
    fun `the same type comes first`() {
        val here = listOf(category(1, CONTENT_TYPE_ALL), category(2, CONTENT_TYPE_NOVEL))
        assertEquals(2L, here.restoreMatch(CONTENT_TYPE_NOVEL)?.id)
    }

    @Test
    fun `a category that now holds everything is used and not made twice`() {
        assertEquals(1L, listOf(category(1, CONTENT_TYPE_ALL)).restoreMatch(CONTENT_TYPE_NOVEL)?.id)
    }

    @Test
    fun `a category that became novels only does not stand for one with everything`() {
        assertNull(listOf(category(1, CONTENT_TYPE_NOVEL)).restoreMatch(CONTENT_TYPE_ALL))
    }

    @Test
    fun `a manga never goes into a category for novels, nor a novel into one for manga`() {
        assertNull(listOf(category(1, CONTENT_TYPE_NOVEL)).restoreTarget(CONTENT_TYPE_ALL, isNovel = false))
        assertNull(listOf(category(1, CONTENT_TYPE_MANGA)).restoreTarget(CONTENT_TYPE_MANGA, isNovel = true))
    }

    @Test
    fun `a novel finds the category of the same name that takes it`() {
        val here = listOf(category(1, CONTENT_TYPE_MANGA), category(2, CONTENT_TYPE_NOVEL))
        assertEquals(2L, here.restoreTarget(CONTENT_TYPE_MANGA, isNovel = true)?.id)
    }

    @Test
    fun `a book not marked as a novel keeps the category its backup names`() {
        assertEquals(1L, listOf(category(1, CONTENT_TYPE_NOVEL)).restoreTarget(CONTENT_TYPE_NOVEL, isNovel = false)?.id)
    }
}
