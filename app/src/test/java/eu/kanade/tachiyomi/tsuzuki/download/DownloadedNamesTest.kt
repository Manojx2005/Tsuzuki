package eu.kanade.tachiyomi.tsuzuki.download

import eu.kanade.tachiyomi.data.download.DownloadProvider
import eu.kanade.tachiyomi.util.lang.Hash.md5
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.library.service.LibraryPreferences

class DownloadedNamesTest {

    private val provider =
        DownloadProvider(mockk(relaxed = true), mockk(relaxed = true), LibraryPreferences(InMemoryPreferenceStore()))

    private val names = listOf(
        "Chapter 1", "Chapter 1: What? * \"Yes\"", "", " ", ".", "abcdef", "Volume?123456", "Part_00ff00. ", "123456",
        "第1章", "x_あ", "é12", "Ch_é1", "Ch\u200B_abcdef",
        "a".repeat(
            230,
        ),
        "あ".repeat(60) + "_abcdef", "facade", "_12345",
        "  abcdef", "Chapter 100000",
    )
    private val scanlators = listOf(null, "", "Group", "gr/oup", "あ", "abcdef", "g".repeat(220))

    @Test
    fun `never rules out a chapter that is found by one of its names`() {
        var checked = 0
        for (name in names) {
            for (scanlator in scanlators) {
                provider.getValidChapterDirNames(name, scanlator, "/c/1").forEach { onDisk ->
                    withClue("'$name' of '$scanlator' stored as '$onDisk'") {
                        DownloadedNames(listOf(onDisk)).mayContain(name, scanlator, "/c/1") shouldBe true
                    }
                    checked++
                }
            }
        }
        (checked > 1_000) shouldBe true
    }

    @Test
    fun `rules out other chapters when every download has a code`() {
        val stored = DownloadedNames(listOf("Chapter 1_" + md5("/c/1").take(6)))

        stored.mayContain("Chapter 1", null, "/c/1") shouldBe true
        stored.mayContain("Chapter 2", "Group", "/c/2") shouldBe false
    }

    @Test
    fun `rules out nothing when a download has no code`() {
        DownloadedNames(listOf("Chapter 1")).mayContain("Chapter 2", null, "/c/2") shouldBe true
    }
}
