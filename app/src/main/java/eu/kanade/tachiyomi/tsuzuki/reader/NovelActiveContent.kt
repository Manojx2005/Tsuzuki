package eu.kanade.tachiyomi.tsuzuki.reader

import org.jsoup.Jsoup

// Cheap test first: nearly every chapter has none of these and is passed through untouched.
private val activeContent = Regex(
    """[\s/"']on[a-z]+\s*=|script|<(iframe|frame|object|embed|meta|base)""",
    RegexOption.IGNORE_CASE,
)
private const val ACTIVE_ELEMENTS = "script, iframe, frame, object, embed, meta[http-equiv], base"
private val linkAttributes = listOf("href", "src", "action", "formaction", "xlink:href", "data")

/**
 * Removes what can still run after the script tags are gone: event handlers, script links and frames. The reader's page
 * has a bridge into the app that every frame can call, so chapter text from a site must not bring code of its own.
 */
internal fun removeActiveContent(html: String): String {
    if (!activeContent.containsMatchIn(html)) return html
    val document = Jsoup.parseBodyFragment(html)
    document.outputSettings().prettyPrint(false)
    val body = document.body()
    body.select(ACTIVE_ELEMENTS).remove()
    body.select("*").forEach { element ->
        element.attributes().asList()
            .filter { (name, value) ->
                name.startsWith("on", ignoreCase = true) ||
                    (name.lowercase() in linkAttributes && value.isScriptLink())
            }
            .forEach { element.removeAttr(it.key) }
    }
    return body.html()
}

/** Browsers ignore whitespace and control characters inside the scheme. */
private fun String.isScriptLink(): Boolean =
    filterNot { it.isWhitespace() || it.isISOControl() }.startsWith("javascript:", ignoreCase = true)
