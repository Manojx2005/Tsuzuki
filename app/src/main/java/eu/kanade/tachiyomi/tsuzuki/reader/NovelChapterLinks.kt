package eu.kanade.tachiyomi.tsuzuki.reader

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLDecoder

/** A chapter a link leads to, and the name of the place in it the link points at. */
internal data class LinkedChapter<T>(val chapter: T, val anchor: String?)

/** What a link is compared with: the stored address of a chapter, and its address on the site. */
internal class LinkableChapter<T>(val chapter: T, val url: String, webUrl: () -> String?) {
    val webUrl: String? by lazy(webUrl)
}

/**
 * Finds the chapter of the same book that a link in a chapter leads to. Idea from Tsundoku `3d4ad134b` (Apache-2.0),
 * with links inside an EPUB added.
 */
internal object NovelChapterLinks {

    private const val EPUB_MARK = ".epub#"
    private val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

    /**
     * [href] as written in the page of [current], or made absolute by the web view: [localHost] is the host it gives
     * pages that have no address of their own. [anchorIsHere] says that the place the link names is in [current].
     */
    fun <T> find(
        href: String,
        current: LinkableChapter<T>,
        chapters: List<LinkableChapter<T>>,
        localHost: String,
        anchorIsHere: Boolean = false,
    ): LinkedChapter<T>? {
        val link = href.trim()
        if (link.isEmpty() || link == "#") return null
        val anchor = anchorOf(link)
        val absolute = if (link.startsWith("//")) "https:$link".toHttpUrlOrNull() else link.toHttpUrlOrNull()
        if (absolute == null && SCHEME.containsMatchIn(link)) return null
        if (link.startsWith("#") && anchorIsHere) return LinkedChapter(current.chapter, anchor)

        val localPath = when {
            absolute == null -> link.substringBefore('#').substringBefore('?')
            absolute.host == localHost -> absolute.encodedPath
            else -> null
        }?.let(::decode)
        if (localPath != null) {
            if (isEpub(current)) return fileInEpub(localPath, anchor, current, chapters, anchorIsHere)
            if (current.webUrl == null) return localFile(localPath, anchor, current, chapters)
        }
        val address = absolute?.takeIf { it.host != localHost }
            ?: current.webUrl?.toHttpUrlOrNull()?.resolve(link)
            ?: return null
        return onSite(address, anchor, chapters)
    }

    /** The name after `#`, as it is written in the chapter it names a place in. */
    fun anchorOf(href: String): String? = decode(href.trim().substringAfter('#', "")).ifEmpty { null }

    private fun isEpub(chapter: LinkableChapter<*>) = chapter.url.contains(EPUB_MARK, ignoreCase = true)

    /**
     * Entries of an EPUB are stored as `book.epub#path/in/the/book.xhtml`, with a second `#` and a name when several
     * entries share one file. The web view drops `../` from a link, so the file name decides and the folders only help.
     */
    private fun <T> fileInEpub(
        path: String,
        anchor: String?,
        current: LinkableChapter<T>,
        chapters: List<LinkableChapter<T>>,
        anchorIsHere: Boolean,
    ): LinkedChapter<T>? {
        val book = current.url.epubFile()
        val here = current.url.pathInEpub()
        val wanted = if (path.trim('/').isEmpty()) here else resolvePath(here, path)
        val name = wanted.substringAfterLast('/')
        val sameName = chapters.filter {
            isEpub(it) && it.url.epubFile() == book &&
                it.url.pathInEpub().substringAfterLast('/').equals(name, ignoreCase = true)
        }
        val asWritten = path.trim('/')
        val file = sameName.firstOrNull { it.url.pathInEpub().equals(wanted, ignoreCase = true) }
            ?: sameName.firstOrNull { it.url.pathInEpub().endsWith("/$asWritten", ignoreCase = true) }
            ?: sameName.firstOrNull()
            ?: return null
        val entries = sameName.filter { it.url.pathInEpub() == file.url.pathInEpub() }
        val chapter = when {
            anchor == null -> entries.first()
            else -> entries.firstOrNull { it.url.anchorInEpub() == anchor }
                ?: entries.firstOrNull { anchorIsHere && it.chapter == current.chapter }
                ?: entries.firstOrNull { it.chapter != current.chapter }
                ?: entries.first()
        }
        return LinkedChapter(chapter.chapter, anchor)
    }

    private fun String.epubFile() = substring(0, indexOf(EPUB_MARK, ignoreCase = true) + EPUB_MARK.length)
    private fun String.insideEpub() = substring(indexOf(EPUB_MARK, ignoreCase = true) + EPUB_MARK.length)
    private fun String.pathInEpub() = decode(insideEpub().substringBefore('#'))
    private fun String.anchorInEpub() = decode(insideEpub().substringAfter('#', "")).ifEmpty { null }

    /** A book that is a folder of pages: the page with that name in the same folder. */
    private fun <T> localFile(
        path: String,
        anchor: String?,
        current: LinkableChapter<T>,
        chapters: List<LinkableChapter<T>>,
    ): LinkedChapter<T>? {
        val name = path.trim('/').substringAfterLast('/').ifEmpty { return null }
        val folder = current.url.substringBeforeLast('/', "")
        return chapters.firstOrNull {
            it.url.substringBeforeLast('/', "") == folder &&
                it.url.substringAfterLast('/').equals(name, ignoreCase = true)
        }?.let { LinkedChapter(it.chapter, anchor) }
    }

    private fun <T> onSite(address: HttpUrl, anchor: String?, chapters: List<LinkableChapter<T>>): LinkedChapter<T>? {
        val wanted = address.pageKey()
        val matches = chapters.filter { it.webUrl?.toHttpUrlOrNull()?.pageKey() == wanted }
        // Sites that show every chapter on one page tell them apart by the part after "#".
        val chapter = matches.singleOrNull() ?: matches.singleOrNull {
            anchor != null && decode(it.webUrl.orEmpty().substringAfter('#', "")) == anchor
        }
        return chapter?.let { LinkedChapter(it.chapter, anchor) }
    }

    /** Two addresses with the same key are the same page, whichever scheme, `www.` or last slash they carry. */
    private fun HttpUrl.pageKey(): List<Any?> = listOf(
        host.removePrefix("www."),
        port.takeIf { it != HttpUrl.defaultPort(scheme) },
        pathSegments.dropLastWhile { it.isEmpty() },
        query?.ifEmpty { null },
    )

    private fun resolvePath(from: String, path: String): String {
        if (path.startsWith("/")) return path.trimStart('/')
        val folders = from.split('/').dropLast(1).toMutableList()
        for (part in path.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> folders.removeLastOrNull()
                else -> folders += part
            }
        }
        return folders.joinToString("/")
    }

    private fun decode(value: String): String =
        if ('%' !in value) {
            value
        } else {
            runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrDefault(value)
        }
}
