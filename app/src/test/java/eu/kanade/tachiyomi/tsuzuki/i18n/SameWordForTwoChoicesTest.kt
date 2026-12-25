package eu.kanade.tachiyomi.tsuzuki.i18n

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Two choices of one group (an enum, a list, a map or a `when` that names them) must not read the same in any
 * language: "Reading" and "Watching" may share a word, but then only one of them can be picked by its name.
 */
class SameWordForTwoChoicesTest {

    private val root = listOf(File(".."), File(".")).first { File(it, "i18n/src/commonMain").isDirectory }

    @Test
    fun choicesOfOneGroupReadDifferentlyInEveryLanguage() {
        val base = texts("base")
        val languages = listOf("base", "de", "es", "fr", "ja", "ko", "pt-rBR", "zh-rCN")
            .associateWith { base + texts(it) }
        val groups = sourceFiles().flatMap { file -> choiceGroups(file.readText()).map { file.name to it } }
        assertTrue(groups.size > 200, "only ${groups.size} groups of choices found")

        val doubles = groups.filter { (file, _) -> file !in NOT_CHOICES }.flatMap { (file, keys) ->
            languages.flatMap { (language, texts) ->
                keys.filter { it in texts }
                    .groupBy { texts.getValue(it).trim().trimEnd('.', '…', ':').lowercase() }
                    .filterValues { it.size > 1 }
                    .map { (word, same) -> "$file, $language: \"$word\" is ${same.joinToString(" and ")}" }
            }
        }

        assertEquals(emptyList<String>(), doubles.distinct())
    }

    private fun sourceFiles() = listOf("app", "domain", "presentation-core").flatMap { module ->
        File(root, "$module/src/main").walkTopDown().filter { it.extension == "kt" }
    }

    /** The texts named between the brackets of each group, as `MR.name`, `TDMR.name` or `R.name`. */
    private fun choiceGroups(source: String): List<List<String>> = groupStart.findAll(source)
        .map { start -> source.substring(start.range.last, closingBracket(source, start.range.last)) }
        .map { block ->
            textName.findAll(block).map { "${it.groupValues[1]}.${it.groupValues[2]}" }.distinct().toList()
        }
        .filter { it.size in 2..MOST_CHOICES }
        .toList()

    private fun closingBracket(source: String, open: Int): Int {
        val opening = source[open]
        val closing = if (opening == '(') ')' else '}'
        var depth = 0
        for (index in open until source.length) {
            when (source[index]) {
                opening -> depth++
                closing -> if (--depth == 0) return index
            }
        }
        return source.length
    }

    private fun texts(language: String): Map<String, String> {
        val android = if (language == "base") "values" else "values-$language"
        return listOf(
            "MR" to "i18n/src/commonMain/moko-resources/$language",
            "TDMR" to "i18n-novel/src/commonMain/moko-resources/$language",
            "R" to "app/src/main/res/$android",
        ).flatMap { (owner, folder) ->
            File(root, folder).listFiles { file -> file.extension == "xml" }.orEmpty().flatMap { file ->
                val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
                    .getElementsByTagName("string")
                (0 until strings.length).map { strings.item(it) }.map {
                    "$owner.${it.attributes.getNamedItem("name").nodeValue}" to it.textContent
                }
            }
        }.toMap()
    }

    private companion object {
        const val MOST_CHOICES = 45

        /** These name one thing at a time, or a long and a short form of the same action. */
        val NOT_CHOICES = setOf("LibraryPager.kt", "LibraryUpdateNotifier.kt", "TsuzukiSelectionActions.kt")

        val textName = Regex("""\b(MR|TDMR|R)\.strings?\.(\w+)""")
        val groupStart = Regex(
            """(?:\b(?:persistentMapOf|persistentListOf|mapOf|listOf|listOfNotNull|arrayOf|buildMap|buildList)\b""" +
                """(?:<[^(]*>)?\s*|enum class \w+\s*\([^)]*\)[^{]*|\bwhen\s*(?:\([^)]*\))?\s*)[({]""",
        )
    }
}
