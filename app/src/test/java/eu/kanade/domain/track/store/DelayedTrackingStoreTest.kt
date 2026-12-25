package eu.kanade.domain.track.store

import android.content.Context
import android.content.SharedPreferences
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class DelayedTrackingStoreTest {

    private val saved = mutableMapOf<String, Float>()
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

    private fun context(): Context {
        val editor = mockk<SharedPreferences.Editor>(relaxUnitFun = true)
        every { editor.putFloat(any(), any()) } answers {
            saved[firstArg<String>()] = secondArg<Float>()
            editor
        }
        every { editor.remove(any()) } answers {
            saved.remove(firstArg<String>())
            editor
        }
        val preferences = mockk<SharedPreferences>()
        every { preferences.edit() } returns editor
        every { preferences.getFloat(any(), any()) } answers { saved[firstArg<String>()] ?: secondArg<Float>() }
        every { preferences.all } answers { saved.toMap() }
        return mockk { every { getSharedPreferences(any(), any()) } returns preferences }
    }
}
