package eu.kanade.tachiyomi.tsuzuki.download

import com.hippo.unifile.UniFile
import logcat.LogPriority
import logcat.asLog
import logcat.logcat
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Gives a finished download its real name. Throws when the storage refuses, so that the chapter is not marked as
 * downloaded and its pages are kept for the next try.
 */
internal fun publishDownload(download: UniFile, parent: UniFile, name: String) {
    if (!download.renameTo(name) && parent.findFile(name) == null) throw IOException("Could not rename to $name")
}

/** Writes [file], or leaves nothing behind when that fails halfway, for example because the storage is full. */
internal fun writeOrDelete(file: File, write: (OutputStream) -> Unit) {
    try {
        file.outputStream().use(write)
    } catch (e: Throwable) {
        file.delete()
        throw e
    }
}

/** The stream of a picked file, or null when it was removed or may no longer be read. */
internal fun openOrNull(open: () -> InputStream?): InputStream? = try {
    open()
} catch (e: IOException) {
    logcat("FolderCopy", LogPriority.ERROR) { "Failed to open a picked file\n${e.asLog()}" }
    null
} catch (e: SecurityException) {
    logcat("FolderCopy", LogPriority.ERROR) { "Failed to open a picked file\n${e.asLog()}" }
    null
}

/** Copies [input] to [target]. When that fails halfway the incomplete [target] is removed and the result is false. */
internal fun copyOrDelete(input: InputStream, target: UniFile): Boolean = try {
    input.use { source -> target.openOutputStream().use { source.copyTo(it) } }
    true
} catch (e: IOException) {
    logcat("FolderCopy", LogPriority.ERROR) { "Failed to copy to ${target.name}\n${e.asLog()}" }
    target.delete()
    false
}

/**
 * Copies everything in [src] to [dest]. Returns true only if every child was copied; after a false result the
 * original must be kept. A folder that can't be read (storage removed or no longer allowed) is not an empty one.
 */
internal fun copyFolderContents(src: UniFile, dest: UniFile): Boolean {
    val children = src.listFiles() ?: return false
    var ok = true
    children.forEach { child ->
        val name = child.name
        if (name == null) {
            ok = false
            return@forEach
        }
        if (child.isDirectory) {
            val destChild = dest.findFile(name)?.takeIf { it.isDirectory } ?: dest.createDirectory(name)
            if (destChild == null || !copyFolderContents(child, destChild)) ok = false
        } else {
            val out = dest.createFile(name)
            if (out == null) {
                ok = false
            } else {
                try {
                    child.openInputStream().use { input -> out.openOutputStream().use { input.copyTo(it) } }
                } catch (e: IOException) {
                    logcat("FolderCopy", LogPriority.ERROR) { "Failed to copy download '$name': ${e.message}" }
                    ok = false
                }
            }
        }
    }
    return ok
}
