package eu.kanade.tachiyomi.tsuzuki.track

import eu.kanade.tachiyomi.data.track.Tracker
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.track.model.Track
import eu.kanade.tachiyomi.data.database.models.Track as DbTrack

class TrackerProgressTest {

    @Test
    fun `a tracker that is further is not set back`() = runTest {
        val tracker = tracker(remoteChapter = 50.0)

        tracker.raiseProgress(track(lastChapterRead = 5.0), 6.0).lastChapterRead shouldBe 50.0

        coVerify(exactly = 0) { tracker.update(any(), any()) }
    }

    @Test
    fun `a tracker that is behind gets the chapter, and its new status is saved`() = runTest {
        val tracker = tracker(remoteChapter = 5.0)

        val saved = tracker.raiseProgress(track(lastChapterRead = 5.0), 6.0)

        saved.lastChapterRead shouldBe 6.0
        saved.status shouldBe READING
        coVerify(exactly = 1) { tracker.update(match { it.last_chapter_read == 6.0 }, true) }
    }

    @Test
    fun `linking a book read to the end keeps it finished`() = runTest {
        val tracker = mockk<Tracker> {
            coEvery { setRemoteLastChapterRead(any(), any()) } answers {
                firstArg<DbTrack>().apply {
                    last_chapter_read = secondArg<Int>().toDouble()
                    status = COMPLETED
                    finished_reading_date = 1_000L
                }
            }
        }

        val sent = tracker.sendLocalProgress(track(lastChapterRead = 0.0), 100.5)

        sent.status shouldBe COMPLETED
        sent.finishDate shouldBe 1_000L
        sent.lastChapterRead shouldBe 100.5
    }

    private fun tracker(remoteChapter: Double) = mockk<Tracker> {
        coEvery { refresh(any()) } answers {
            firstArg<DbTrack>().apply { last_chapter_read = remoteChapter }
        }
        coEvery { update(any(), any()) } answers {
            firstArg<DbTrack>().apply { status = READING }
        }
    }

    private fun track(lastChapterRead: Double) = Track(
        id = 1,
        mangaId = 2,
        trackerId = 3,
        remoteId = 4,
        libraryId = 5,
        title = "Book",
        lastChapterRead = lastChapterRead,
        totalChapters = 100,
        status = PLANNED,
        score = 0.0,
        remoteUrl = "",
        startDate = 0,
        finishDate = 0,
        private = false,
    )

    private companion object {
        const val PLANNED = 5L
        const val READING = 1L
        const val COMPLETED = 2L
    }
}
