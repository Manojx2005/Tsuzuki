package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import android.net.Uri
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.backup.create.creators.CategoriesBackupCreator
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException

/** Android stops a running backup and starts it again with the same input. */
class BackupCreatorStoppedTest {

    private val context = mockk<Context>(relaxed = true)
    private val uri = mockk<Uri>()
    private val file = mockk<UniFile>(relaxed = true).also { every { it.isFile } returns true }

    @BeforeEach
    fun setUp() {
        mockkStatic(UniFile::class)
        every { UniFile.fromUri(any(), any()) } returns file
    }

    @AfterEach
    fun tearDown() = unmockkStatic(UniFile::class)

    @Test
    fun `a stopped manual backup keeps the file the person chose`() {
        assertThrows<CancellationException> { backupFailingWith(CancellationException("stopped")) }

        verify(exactly = 0) { file.delete() }
    }

    @Test
    fun `a manual backup that fails removes its unfinished file`() {
        assertThrows<IOException> { backupFailingWith(IOException("full")) }

        verify(exactly = 1) { file.delete() }
    }

    private fun backupFailingWith(error: Exception) {
        val categories = mockk<CategoriesBackupCreator>()
        coEvery { categories.invoke() } throws error
        val creator = BackupCreator(
            context = context,
            isAutoBackup = false,
            parser = ProtoBuf,
            getFavorites = mockk(),
            backupPreferences = mockk(),
            mangaRepository = mockk(),
            sourceManager = mockk(),
            categoriesBackupCreator = categories,
            mangaBackupCreator = mockk(),
            preferenceBackupCreator = mockk(),
            extensionStoresBackupCreator = mockk(),
            sourcesBackupCreator = mockk(),
        )
        runBlocking { creator.backup(uri, BackupOptions()) }
    }
}
