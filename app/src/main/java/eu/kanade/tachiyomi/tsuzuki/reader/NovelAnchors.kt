package eu.kanade.tachiyomi.tsuzuki.reader

import android.text.SpannableStringBuilder
import android.text.Spanned
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * The named places (`id`, `<a name>`) of one chapter in the text view. `Html.fromHtml` drops them, so each is written
 * into the text as a few characters that no text uses, taken out again right after, and remembered as a mark.
 */
internal class NovelAnchors {

    private val names = mutableListOf<String>()

    private class Mark(val name: String)

    fun writeInto(doc: Document) {
        names.clear()
        doc.body().select("[id], a[name]").forEach { element ->
            val name = element.id().ifEmpty { element.attr("name") }.ifEmpty { return@forEach }
            val target = firstVisible(element) ?: return@forEach
            val mark = anchorMark(names.size)
            names += name
            if (target is TextNode) {
                // After leading spaces: Html.fromHtml drops those at the start of a paragraph only.
                val text = target.wholeText
                val start = text.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                target.text(text.substring(0, start) + mark + text.substring(start))
            } else {
                target.before(TextNode(mark))
            }
        }
    }

    /** The first text or picture in [element], or after it when it is empty. */
    private fun firstVisible(element: Element): Node? {
        var node: Node? = element
        while (node != null) {
            if (node is TextNode && !node.isBlank) return node
            if (node is Element && node.normalName() == "img") return node
            node = if (node.childNodeSize() > 0) node.childNode(0) else after(node)
        }
        return null
    }

    private fun after(node: Node): Node? {
        var current: Node? = node
        while (current != null) {
            current.nextSibling()?.let { return it }
            current = current.parent()
        }
        return null
    }

    /** Takes the characters out of [text] again, before anything looks at it. */
    fun lift(text: SpannableStringBuilder) {
        anchorMarks(text).asReversed().forEach { (range, index) ->
            text.delete(range.first, range.last + 1)
            val name = names.getOrNull(index) ?: return@forEach
            text.setSpan(Mark(name), range.first, range.first, Spanned.SPAN_MARK_MARK)
        }
    }

    /** Where each name is in the finished [text]; the first one wins when a name is used twice. */
    fun offsets(text: SpannableStringBuilder): Map<String, Int> {
        val result = HashMap<String, Int>()
        text.getSpans(0, text.length, Mark::class.java).forEach { mark ->
            val offset = text.getSpanStart(mark)
            result.merge(mark.name, offset, ::minOf)
            text.removeSpan(mark)
        }
        return result
    }
}

// Unicode sets U+FDD0 to U+FDEF aside for a program's own use; they are never part of a text.
private const val MARK_START = '\uFDD0'
private const val MARK_ZERO = '\uFDD1'

internal fun anchorMark(index: Int): String =
    MARK_START + index.toString().map { MARK_ZERO + (it - '0') }.joinToString("")

/** The marks in [text] in order, each with its index. */
internal fun anchorMarks(text: CharSequence): List<Pair<IntRange, Int>> {
    val marks = mutableListOf<Pair<IntRange, Int>>()
    var i = 0
    while (i < text.length) {
        if (text[i] != MARK_START) {
            i++
            continue
        }
        var end = i + 1
        var index = 0
        while (end < text.length && text[end] - MARK_ZERO in 0..9) {
            index = index * 10 + (text[end] - MARK_ZERO)
            end++
        }
        marks += (i until end) to index
        i = end
    }
    return marks
}
