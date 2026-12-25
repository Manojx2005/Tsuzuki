package eu.kanade.tachiyomi.tsuzuki.reader

/** Longer than this, the text around a chapter's name is a paragraph and not the rest of its title. */
private const val MAX_EXTRA_LENGTH = 80

private const val DECORATION = " \t\u00A0\u3000\"'“”‘’«»「」『』()[]【】*_"
private const val SEPARATORS = ":：-–—―|｜/~～・.．"

private val chapterNumber =
    Regex("""\b(chapter|ch\.?|episode|ep\.?|part)\s*\d+|第.{1,8}?[章話话回節节]""", RegexOption.IGNORE_CASE)

/**
 * Whether [text] is the title of the chapter called [name], perhaps with the book, the number or a subtitle around it
 * ("Chapter 5 - Rain"), and not a line of the story that happens to use the name ("The rain fell on").
 */
internal fun isTitleWithExtras(text: String, name: String): Boolean {
    val start = text.indexOf(name)
    if (start < 0 || text.length - name.length > MAX_EXTRA_LENGTH) return false
    val before = text.substring(0, start).trim { it in DECORATION }
    val rest = text.substring(start + name.length)
    val after = rest.trim { it in DECORATION }
    val numbered = chapterNumber.containsMatchIn(name)
    // "Chapter 1" is not the start of "Chapter 10"
    if (numbered && name.last().isDigit() && rest.firstOrNull()?.isDigit() == true) return false

    val beginsTitle = before.isEmpty() || before.last() in SEPARATORS ||
        chapterNumber.findAll(before).lastOrNull()?.range?.last == before.lastIndex
    val endsTitle = after.all { it in SEPARATORS } || numbered || (after.first() in SEPARATORS && after.first() != '.')
    return beginsTitle && endsTitle
}
