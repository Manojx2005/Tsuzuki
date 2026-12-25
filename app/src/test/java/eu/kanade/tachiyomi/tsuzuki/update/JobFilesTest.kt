package eu.kanade.tachiyomi.tsuzuki.update

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class JobFilesTest {

    @TempDir
    lateinit var folder: File

    @Test
    fun `a job that Android runs again finds its books`() {
        val file = File(folder, "update_job_ids_1.txt").apply { writeText("3,5,8") }

        readJobIds(file.path)?.toList() shouldBe listOf(3L, 5L, 8L)
        readJobIds(file.path)?.toList() shouldBe listOf(3L, 5L, 8L)
        readJobIds(File(folder, "missing.txt").path) shouldBe null
    }

    @Test
    fun `only the files of the same kind of job are removed`() {
        val old = File(folder, "migration_job_1.dat").apply { writeText("") }
        val current = File(folder, "migration_job_2.dat").apply { writeText("") }
        val other = File(folder, "clear_job_ids_1.txt").apply { writeText("") }

        deleteOldJobFiles(folder, "migration_job_", keep = current)

        listOf(old, current, other).map { it.exists() } shouldBe listOf(false, true, true)
    }
}
