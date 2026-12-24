package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupManga
import io.kotest.matchers.shouldBe
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

@OptIn(ExperimentalSerializationApi::class)
class RestoredScheduleTest {
    private val window = 100L to 300L
    private val book = Manga.create()

    @Serializable
    private class BookBefore(
        @ProtoNumber(1) val source: Long,
        @ProtoNumber(2) val url: String,
        @ProtoNumber(3) val title: String,
    )

    @Test
    fun `a backup keeps the next update and older backups still open`() {
        val saved = ProtoBuf.encodeToByteArray(BackupManga(source = 1, url = "/a", title = "A", nextUpdate = 250))
        ProtoBuf.decodeFromByteArray<BackupManga>(saved).getMangaImpl().nextUpdate shouldBe 250

        val old = ProtoBuf.decodeFromByteArray<BackupManga>(ProtoBuf.encodeToByteArray(BookBefore(1, "/a", "A")))
        old.getMangaImpl().title shouldBe "A"
        old.getMangaImpl().nextUpdate shouldBe 0
    }

    @Test
    fun `a new book takes the backup's date only while it is ahead`() {
        book.copy(nextUpdate = 250).restoredNextUpdate(window) shouldBe 250
        book.copy(nextUpdate = 99).restoredNextUpdate(window) shouldBe null
        book.restoredNextUpdate(window) shouldBe null
    }

    @Test
    fun `a book already here keeps its own date and interval`() {
        val local = book.copy(nextUpdate = 200, fetchInterval = -3)
        val backup = book.copy(nextUpdate = 250)

        val merged = backup.withLocalSchedule(local, backup)
        merged.nextUpdate shouldBe 200
        merged.fetchInterval shouldBe -3
        backup.withLocalSchedule(local.copy(nextUpdate = 0), backup).nextUpdate shouldBe 250
    }
}
