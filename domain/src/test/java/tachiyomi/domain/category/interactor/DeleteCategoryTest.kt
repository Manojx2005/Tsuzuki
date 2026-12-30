package tachiyomi.domain.category.interactor

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences

class DeleteCategoryTest {

    @Test
    fun `the default category keeps its place before all others`() = runTest {
        val categories = mockk<CategoryRepository>(relaxed = true)
        coEvery { categories.getAll() } returns listOf(
            Category(id = 0, name = "", order = -1, flags = 0),
            Category(id = 3, name = "A", order = 0, flags = 0),
            Category(id = 5, name = "B", order = 2, flags = 0),
        )

        val library = mockk<LibraryPreferences> {
            every { defaultCategory.get() } returns -1
            every { updateCategories.get() } returns emptySet()
            every { updateCategoriesExclude.get() } returns emptySet()
        }
        val downloads = mockk<DownloadPreferences> {
            every { removeExcludeCategories.get() } returns emptySet()
            every { downloadNewChapterCategories.get() } returns emptySet()
            every { downloadNewChapterCategoriesExclude.get() } returns emptySet()
        }

        DeleteCategory(categories, library, downloads).await(4)

        coVerify { categories.updateAllOrders(listOf(3, 5)) }
    }
}
