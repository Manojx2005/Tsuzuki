package tachiyomi.source.local

import android.content.Context
import com.hippo.unifile.UniFile
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.source.local.io.LocalSourceFileSystem

class LocalSourceMissingFolderTest {
    private val context = mockk<Context>()

    @BeforeEach
    fun setUp() {
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { context.stringResource(any<StringResource>()) } returns ""
        every { context.stringResource(any<StringResource>(), *anyVararg()) } returns "Invalid location"
    }

    @AfterEach
    fun tearDown() = unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")

    @Suppress("DEPRECATION")
    private fun chaptersOf(folder: UniFile?): Result<List<SChapter>> {
        val fileSystem = mockk<LocalSourceFileSystem> { every { getMangaDirectory("Book") } returns folder }
        val source = LocalSource(context, fileSystem, mockk(relaxed = true))
        val book = SManga.create().apply {
            url = "Book"
            title = "Book"
        }
        return runCatching { runBlocking { source.getChapterList(book) } }
    }

    @Test
    fun `a book whose folder can not be reached fails instead of having no chapters`() {
        assertTrue(chaptersOf(null).isFailure)
        assertTrue(chaptersOf(mockk { every { listFiles() } returns null }).isFailure)
    }

    @Test
    fun `an empty folder has no chapters`() {
        val empty = mockk<UniFile> { every { listFiles() } returns emptyArray() }
        assertEquals(emptyList<SChapter>(), chaptersOf(empty).getOrThrow())
    }
}
