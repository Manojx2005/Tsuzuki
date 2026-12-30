package eu.kanade.tachiyomi.tsuzuki.reader

/**
 * Adds the chapter the reader was asked to open when a filter, such as a hidden translator group, left it out.
 * [all] is only read when it is missing.
 */
internal fun <T> List<T>.withRequested(id: Long, idOf: (T) -> Long, all: () -> List<T>): List<T> =
    if (any { idOf(it) == id }) this else this + all().filter { idOf(it) == id }
