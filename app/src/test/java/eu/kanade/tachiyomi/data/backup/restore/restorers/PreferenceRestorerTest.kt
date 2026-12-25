package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.create.BackupCreateJob
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BooleanPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.IntPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.service.LibraryPreferences

class PreferenceRestorerTest {

    private val updateKey = LibraryPreferences.categoryPreferenceKeys.last()
    private val defaultKey = LibraryPreferences.DEFAULT_CATEGORY_PREF_KEY

    @BeforeEach
    fun setUp() {
        mockkObject(LibraryUpdateJob, BackupCreateJob)
        every { LibraryUpdateJob.setupTask(any(), any()) } just runs
        every { BackupCreateJob.setupTask(any(), any()) } just runs
    }

    @AfterEach
    fun tearDown() = unmockkObject(LibraryUpdateJob, BackupCreateJob)

    @Test
    fun `settings come back and one of another kind changes nothing`() = runBlocking {
        val store = InMemoryPreferenceStore(sequenceOf(InMemoryPreference("size", 3, 0)))
        val backup = listOf(
            BackupPreference("size", StringPreferenceValue("large")),
            BackupPreference("on", BooleanPreferenceValue(true)),
        )

        repeat(2) { restore(store, backup) }

        assertEquals(3, store.getInt("size").get())
        assertEquals(true, store.getBoolean("on").get())
    }

    @Test
    fun `a category setting keeps to books or manga when both have that name`() = runBlocking {
        val store = InMemoryPreferenceStore()

        restore(
            store,
            listOf(
                BackupPreference(updateKey, StringSetPreferenceValue(setOf("1"))),
                BackupPreference(defaultKey, IntPreferenceValue(1)),
            ),
        )

        assertEquals(setOf("11"), store.getStringSet(updateKey).get())
        assertEquals(11, store.getInt(defaultKey).get())
    }

    @Test
    fun `the built-in category has the same number everywhere`() = runBlocking {
        val store = InMemoryPreferenceStore()

        restore(
            store,
            listOf(
                BackupPreference(updateKey, StringSetPreferenceValue(setOf("0", "2"))),
                BackupPreference(defaultKey, IntPreferenceValue(0)),
            ),
        )

        assertEquals(setOf("0", "12"), store.getStringSet(updateKey).get())
        assertEquals(0, store.getInt(defaultKey, -1).get())
    }

    private suspend fun restore(store: InMemoryPreferenceStore, preferences: List<BackupPreference>) {
        val here = listOf(
            Category(11, "Reading", 1, 0, Category.CONTENT_TYPE_MANGA),
            Category(12, "Reading", 2, 0, Category.CONTENT_TYPE_NOVEL),
        )
        val getCategories = mockk<GetCategories> { coEvery { await() } returns here }
        PreferenceRestorer(mockk(relaxed = true), getCategories, store).restoreApp(
            preferences,
            listOf(
                BackupCategory("Reading", 1, 1, 0, Category.CONTENT_TYPE_MANGA),
                BackupCategory("Reading", 2, 2, 0, Category.CONTENT_TYPE_NOVEL),
            ),
        )
    }
}
