package tachiyomi.source.local.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class EpubDateTest {

    private val zone = ZoneId.of("Asia/Tokyo")

    @Test
    fun `dates are read with each kind of offset and without a time`() {
        val expected = Instant.parse("2020-05-04T10:00:00Z").toEpochMilli()

        assertEquals(expected, epubDate("2020-05-04T10:00:00Z", zone))
        assertEquals(expected, epubDate("2020-05-04T19:00:00+0900", zone))
        assertEquals(expected, epubDate(" 2020-05-04T19:00:00+09:00 ", zone))
        assertEquals(Instant.parse("2020-05-03T15:00:00Z").toEpochMilli(), epubDate("2020-05-04", zone))
        assertNull(epubDate("spring", zone))
    }
}
