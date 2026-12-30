package eu.kanade.domain.track.store

import android.content.Context
import android.content.SharedPreferences
import eu.kanade.tachiyomi.tsuzuki.track.ReadDays
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class DelayedTrackingStoreTest {

    private val saved = mutableMapOf<String, Any>()
    private val store = DelayedTrackingStore(context())

    @Test
    fun `sending an earlier chapter keeps the later one that is still waiting`() {
        store.add(trackId = 1, lastChapterRead = 12.0)

        store.removeUpTo(trackId = 1, lastChapterRead = 6.0)

        store.getItems().single().lastChapterRead shouldBe 12f
    }

    @Test
    fun `a chapter the tracker already has stops waiting`() {
        store.add(trackId = 1, lastChapterRead = 10.1)
        store.add(trackId = 2, lastChapterRead = 3.0)

        store.removeUpTo(trackId = 1, lastChapterRead = 10.1)
        store.removeUpTo(trackId = 2, lastChapterRead = 5.0)

        store.getItems() shouldBe emptyList()
    }

    @Test
    fun `chapters sent later keep the days they were read`() {
        store.add(trackId = 1, lastChapterRead = 1.0, now = 100)
        store.add(trackId = 1, lastChapterRead = 2.0, now = 200)
        // Trying to send it again is not reading it again
        store.add(trackId = 1, lastChapterRead = 2.0, now = 900)

        store.getItems().map { it.trackId } shouldBe listOf(1L)
        store.readDays(trackId = 1, chapterNumber = 2.0, now = 999) shouldBe ReadDays(100, 200)
        store.readDays(trackId = 1, chapterNumber = 3.0, now = 999) shouldBe ReadDays(100, 999)

        store.remove(1)
        saved.isEmpty() shouldBe true
        store.readDays(trackId = 1, chapterNumber = 1.0, now = 999) shouldBe ReadDays(999, 999)
    }

    @Test
    fun `a chapter saved by an older version has no days`() {
        saved["1"] = 4f

        store.getItems().single().lastChapterRead shouldBe 4f
        store.readDays(trackId = 1, chapterNumber = 4.0, now = 999) shouldBe ReadDays(999, 999)
    }

    private fun context(): Context {
        val editor = mockk<SharedPreferences.Editor>(relaxUnitFun = true)
        every { editor.putFloat(any(), any()) } answers {
            saved[firstArg<String>()] = secondArg<Float>()
            editor
        }
        every { editor.putLong(any(), any()) } answers {
            saved[firstArg<String>()] = secondArg<Long>()
            editor
        }
        every { editor.remove(any()) } answers {
            saved.remove(firstArg<String>())
            editor
        }
        val preferences = mockk<SharedPreferences>()
        every { preferences.edit() } returns editor
        every { preferences.getFloat(any(), any()) } answers {
            saved[firstArg<String>()] as Float? ?: secondArg<Float>()
        }
        every { preferences.getLong(any(), any()) } answers { saved[firstArg<String>()] as Long? ?: secondArg<Long>() }
        every { preferences.contains(any()) } answers { firstArg<String>() in saved }
        every { preferences.all } answers { saved.toMap() }
        return mockk { every { getSharedPreferences(any(), any()) } returns preferences }
    }
}
