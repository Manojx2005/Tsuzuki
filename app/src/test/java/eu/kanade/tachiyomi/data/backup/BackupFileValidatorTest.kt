package eu.kanade.tachiyomi.data.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BooleanPreferenceValue
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupCategory
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupEntry
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.i18n.stringResource
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.GZIPOutputStream

class BackupFileValidatorTest {
    private val uri = mockk<Uri>()

    @Test
    fun rejectsGzipWithOnlyAnUnknownProtobufField() {
        // Field 150, wire type 2, one byte of unrelated payload.
        val bytes = gzip(byteArrayOf(0xb2.toByte(), 0x09, 0x01, 0x00))
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        try {
            every { any<Context>().stringResource(any()) } returns "Invalid backup"
            val failure = assertThrows(IOException::class.java) {
                runTest { validator(bytes).validate(uri) }
            }
            assertEquals("Invalid backup", failure.message)
        } finally {
            unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        }
    }

    @Test
    fun acceptsSettingsOnlyBackupWithoutLibraryRecords() = runTest {
        val backup = Backup(
            backupManga = emptyList(),
            backupPreferences = listOf(BackupPreference("reader_setting", BooleanPreferenceValue(true))),
        )
        val bytes = gzip(ProtoBuf.encodeToByteArray(Backup.serializer(), backup))
        assertEquals(BackupFileValidator.Contents(0, 0, 0), validator(bytes).validate(uri).contents)
    }

    @Test
    fun acceptsAndCountsAnimeShelvesWithoutOtherRecords() = runTest {
        val backup = AnimeShelvesOnlyBackup(listOf(AnimeBackupCategory("Watch later", id = 1)))
        val bytes = gzip(ProtoBuf.encodeToByteArray(AnimeShelvesOnlyBackup.serializer(), backup))
        mockkObject(TsuzukiAnime)
        try {
            every { TsuzukiAnime.inBackups } returns true
            assertEquals(
                BackupFileValidator.Contents(0, 0, 0, BackupFileValidator.AnimeContents(shelves = 1)),
                validator(bytes).validate(uri).contents,
            )
        } finally {
            unmockkObject(TsuzukiAnime)
        }
    }

    @Test
    fun countsADamagedBookForARestoreButRefusesItInANewBackup() = runTest {
        val book = ProtoBuf.encodeToByteArray(
            Backup.serializer(),
            Backup(backupManga = listOf(BackupManga(source = 1, url = "/book"))),
        )
        val bytes = gzip(book + DAMAGED_BOOK + book)
        assertEquals(
            BackupFileValidator.Contents(2, 0, 0, damaged = 1),
            validator(bytes).validate(uri, skipDamaged = true).contents,
        )
        assertTrue(runCatching { validator(bytes).validate(uri) }.isFailure)
    }

    @Test
    fun refusesAFileWithoutOneReadableEntry() = runTest {
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        try {
            every { any<Context>().stringResource(any()) } returns "Invalid backup"
            val result = runCatching { validator(gzip(DAMAGED_BOOK)).validate(uri, skipDamaged = true) }
            assertEquals("Invalid backup", result.exceptionOrNull()?.message)
        } finally {
            unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        }
    }

    @Test
    fun refusesAnimeBackupWithOnlyDamagedEntries() = runTest {
        mockkObject(TsuzukiAnime)
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        try {
            every { TsuzukiAnime.inBackups } returns true
            every { any<Context>().stringResource(any()) } returns "Invalid backup"
            val failure = runCatching {
                validator(gzip(DAMAGED_ANIME)).validate(uri, skipDamaged = true)
            }.exceptionOrNull()
            assertEquals("Invalid backup", failure?.message)
        } finally {
            unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
            unmockkObject(TsuzukiAnime)
        }
    }

    @Test
    fun countsDamagedAnimeWhenAtLeastOneEntryIsReadable() = runTest {
        val anime = ProtoBuf.encodeToByteArray(
            AnimeEntriesOnlyBackup.serializer(),
            AnimeEntriesOnlyBackup(listOf(AnimeBackupEntry(1, "/show"))),
        )
        val bytes = gzip(DAMAGED_ANIME + anime)
        mockkObject(TsuzukiAnime)
        try {
            every { TsuzukiAnime.inBackups } returns true
            val result = validator(bytes).validate(uri, skipDamaged = true)
            assertEquals(1, result.contents.anime.entries)
            assertEquals(1, result.contents.damaged)
            assertTrue(runCatching { validator(bytes).validate(uri) }.isFailure)
        } finally {
            unmockkObject(TsuzukiAnime)
        }
    }

    @Serializable
    private data class AnimeEntriesOnlyBackup(
        @ProtoNumber(8000) val entries: List<AnimeBackupEntry>,
    )

    @Serializable
    private data class AnimeShelvesOnlyBackup(
        @ProtoNumber(8001) val shelves: List<AnimeBackupCategory>,
    )

    private fun validator(bytes: ByteArray): BackupFileValidator {
        val resolver = mockk<ContentResolver> {
            every { openInputStream(uri) } answers { bytes.inputStream() }
        }
        val context = mockk<Context> { every { contentResolver } returns resolver }
        return BackupFileValidator(context, mockk(), mockk(), ProtoBuf)
    }

    private fun gzip(bytes: ByteArray): ByteArray = ByteArrayOutputStream().also { output ->
        GZIPOutputStream(output).use { it.write(bytes) }
    }.toByteArray()

    private companion object {
        // A book whose address says it is 8 bytes long, with only one there.
        val DAMAGED_BOOK = byteArrayOf(0x0a, 0x03, 0x12, 0x08, 0x41)

        // The same truncated entry under field 8000, the Tsuzuki anime entry field.
        val DAMAGED_ANIME = byteArrayOf(0x82.toByte(), 0xf4.toByte(), 0x03, 0x03, 0x12, 0x08, 0x41)
    }
}
