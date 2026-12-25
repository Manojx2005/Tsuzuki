package eu.kanade.tachiyomi.tsuzuki.migration

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga

class MigrationRerunTest {

    private val inLibrary = Manga.create().copy(favorite = true)
    private val notInLibrary = Manga.create().copy(favorite = false)

    @Test
    fun `a pair replaced before the job was stopped is not migrated again`() {
        isMigrated(current = notInLibrary, target = inLibrary, replace = true) shouldBe true
    }

    @Test
    fun `other pairs still are`() {
        isMigrated(current = inLibrary, target = notInLibrary, replace = true) shouldBe false
        isMigrated(current = inLibrary, target = inLibrary, replace = true) shouldBe false
        isMigrated(current = inLibrary, target = inLibrary, replace = false) shouldBe false
    }
}
