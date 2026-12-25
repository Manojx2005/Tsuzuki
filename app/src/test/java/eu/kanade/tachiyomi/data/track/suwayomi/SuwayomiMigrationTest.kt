package eu.kanade.tachiyomi.data.track.suwayomi

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.model.Track

class SuwayomiMigrationTest {

    private val tracker = spyk(Suwayomi(1)).also { every { it.accept(any()) } returns true }

    private val track = Track(
        id = 1,
        mangaId = 1,
        trackerId = 1,
        remoteId = 10,
        libraryId = null,
        title = "",
        lastChapterRead = 5.0,
        totalChapters = 0,
        status = Suwayomi.READING,
        score = 0.0,
        remoteUrl = "/manga/10",
        startDate = 0,
        finishDate = 0,
        private = false,
    )

    @Test
    fun `a moved book sends its progress to the new one`() {
        val moved = tracker.migrateTrack(track, Manga.create().copy(url = "/manga/25"), mockk())

        moved?.remoteId shouldBe 25L
        moved?.remoteUrl shouldBe "/manga/25"
    }

    @Test
    fun `without an id there is nothing to send progress to`() {
        tracker.migrateTrack(track, Manga.create().copy(url = "/manga/"), mockk()) shouldBe null
    }
}
