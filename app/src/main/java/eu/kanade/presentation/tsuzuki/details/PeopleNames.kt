package eu.kanade.presentation.tsuzuki.details

private val SPACES = Regex("""\s+""")

/** Sources scrape author names with the page's line breaks and loose commas; keep only the names. */
internal fun String.tidyPeopleNames(): String? =
    split(',', '\n').map { it.replace(SPACES, " ").trim() }.filter(String::isNotEmpty).distinct()
        .joinToString(", ").ifEmpty { null }
