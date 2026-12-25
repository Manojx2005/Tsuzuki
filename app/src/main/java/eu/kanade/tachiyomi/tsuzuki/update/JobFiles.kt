package eu.kanade.tachiyomi.tsuzuki.update

import logcat.LogPriority
import logcat.asLog
import logcat.logcat
import java.io.File
import java.io.IOException

/**
 * Reads the book ids of a job that has too many for WorkManager's own input. The file has to stay until the job is
 * done: when Android stops or kills the job it runs it again with the same input.
 */
internal fun readJobIds(path: String): LongArray? = try {
    File(path).readText().split(",").mapNotNull { it.trim().toLongOrNull() }.toLongArray()
} catch (e: IOException) {
    logcat("JobFiles", LogPriority.ERROR) { "Failed to read the ids of a job: $path\n${e.asLog()}" }
    null
}

/** Writes the ids for [readJobIds] to a file of their own in [folder]. */
internal fun writeJobIds(folder: File, prefix: String, ids: List<Long>): File =
    File(folder, "$prefix${System.nanoTime()}.txt").apply { writeText(ids.joinToString(",")) }

/** Removes the files of earlier jobs that were cancelled. Only when none of them can run again. */
internal fun deleteOldJobFiles(folder: File, prefix: String, keep: File? = null) {
    folder.listFiles { file -> file.name.startsWith(prefix) && file != keep }?.forEach { it.delete() }
}
