package eu.kanade.tachiyomi.data.track.mangaupdates

import eu.kanade.tachiyomi.data.database.models.TrackImpl
import eu.kanade.tachiyomi.data.track.mangaupdates.dto.MUListItem
import eu.kanade.tachiyomi.data.track.mangaupdates.dto.MUStatus
import eu.kanade.tachiyomi.data.track.mangaupdates.dto.copyTo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MUListItemTest {
    @Test
    fun `a wish list entry has no read chapters`() {
        assertEquals(0.0, lastRead(MangaUpdates.WISH_LIST))
        assertEquals(1.0, lastRead(MangaUpdates.READING_LIST))
    }

    private fun lastRead(list: Long) =
        MUListItem(listId = list, status = MUStatus(chapter = 1)).copyTo(TrackImpl()).last_chapter_read
}
