package eu.kanade.tachiyomi.tsuzuki.extension

import java.io.File

/**
 * An empty file next to [target], to write an extension to before it takes the place of the old one.
 * The folder doesn't exist until the first extension is installed this way.
 */
internal fun stagingFileFor(target: File): File {
    val directory = checkNotNull(target.parentFile)
    check(directory.isDirectory || directory.mkdirs()) { "Unable to create ${directory.name}" }
    return File.createTempFile(target.name, ".part", directory)
}
