package eu.kanade.tachiyomi.tsuzuki.storage

import com.hippo.unifile.UniFile
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private const val NEW = ".tmp"
private const val OLD = ".old"

/** [restoreReplaced] must not take the old file of a replacement that is still running. */
private val swapLock = Any()

/** Writes [text] next to this file first and then swaps it in, so a full disk or a sudden stop leaves the old text. */
internal fun File.replaceText(text: String) {
    val new = File("$path$NEW")
    try {
        new.writeText(text)
        Files.move(new.toPath(), toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } finally {
        new.delete()
    }
}

/**
 * Like [File.replaceText] for the file [name] in this folder. The old file is moved aside until the new one is in its
 * place; [restoreReplaced] brings it back when the app was stopped in between.
 *
 * It is always a new file: some storage providers don't shorten one that is overwritten. It is written under `.tmp`,
 * because some name a new `.js` file `.es`. Throws when the file can't be replaced; the old one is there again then.
 */
internal fun UniFile.replaceText(name: String, text: String): Unit = synchronized(swapLock) {
    // The name comes from the plugin's own id, so it must not be able to leave this folder.
    require('/' !in name && '\\' !in name) { "Invalid file name" }
    findFile("$name$NEW")?.delete()
    val new = createFile("$name$NEW") ?: throw IOException("Could not create $name")
    try {
        new.openOutputStream().use { it.write(text.toByteArray()) }
        val current = findFile(name)
        if (current != null) {
            findFile("$name$OLD")?.delete()
            if (!current.renameTo("$name$OLD")) throw IOException("Could not move $name aside")
        }
        if (!new.renameTo(name) || !appears(name)) {
            findFile("$name$OLD")?.renameTo(name)
            throw IOException("Could not replace $name")
        }
    } catch (e: Exception) {
        new.delete()
        throw e
    }
    findFile("$name$OLD")?.delete()
}

/** Puts back files that [replaceText] had moved aside when the app was stopped. */
internal fun UniFile.restoreReplaced(): Unit = synchronized(swapLock) {
    listFiles().orEmpty().forEach { file ->
        val name = file.name?.takeIf { it.endsWith(OLD) }?.removeSuffix(OLD) ?: return@forEach
        if (findFile(name) == null) file.renameTo(name) else file.delete()
    }
}

/** Some storage providers list a renamed file only after a moment. */
private fun UniFile.appears(name: String): Boolean {
    repeat(5) { attempt ->
        if (findFile(name) != null) return true
        Thread.sleep(20L shl attempt)
    }
    return findFile(name) != null
}
