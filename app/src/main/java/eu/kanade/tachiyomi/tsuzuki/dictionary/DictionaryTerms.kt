package eu.kanade.tachiyomi.tsuzuki.dictionary

import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

internal enum class DictionaryLanguage(val code: String, val attribution: String, val licenseName: String) {
    English("en", "Princeton University WordNet", "WordNet License"),
    Japanese("ja", "EDRDG JMdict", "CC BY-SA 4.0"),
}

/**
 * @property language the dictionary to search, or null when none of them can hold a word in this script.
 * @property textLanguage the language of the selected text, which may have no dictionary of its own.
 */
internal data class DictionaryTerm(
    val value: String,
    val language: DictionaryLanguage?,
    val textLanguage: String? = language?.code,
) {
    /** The nearest dictionary is searched because the text's own language has none. */
    val isBorrowed: Boolean get() = language != null && textLanguage != language.code
}

private val cjkRun = Regex("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}々〆ー]+")
private val kanaLetter = Regex("[\\p{IsHiragana}\\p{IsKatakana}]")
private val hangulRun = Regex("\\p{IsHangul}+")
private val latinWord = Regex("[\\p{IsLatin}]+(?:[’'\\-][\\p{IsLatin}]+)*")
private val englishPhrase = Regex("${latinWord.pattern}(?:\\s+${latinWord.pattern}){0,4}")
private val otherWord = Regex("[\\p{Lu}\\p{Ll}\\p{Lo}][\\p{L}\\p{M}]*")
private val spaces = Regex("\\s+")

/** Languages in Latin script other than English that sources publish in. */
private val latinLanguages = setOf(
    "ca", "cs", "da", "de", "es", "fi", "fil", "fr", "hr", "hu", "id", "it",
    "ms", "nl", "no", "pl", "pt", "ro", "sk", "sv", "tr", "vi",
)

/**
 * Picks the dictionary from the first word in [selection]. The script decides where it can: kana is Japanese and hangul
 * is Korean. Kanji alone and Latin letters fit several languages, so [bookLanguage] (a language tag) settles those;
 * without one they are read as Japanese and English, the two languages with a dictionary.
 */
internal fun dictionaryTerm(selection: String, bookLanguage: String? = null): DictionaryTerm? {
    val text = Normalizer.normalize(selection.take(256), Normalizer.Form.NFKC)
    val book = bookLanguage?.lowercase()?.split('-', '_')?.first()
    val cjk = cjkRun.find(text)
    val hangul = hangulRun.find(text)
    val latin = englishPhrase.find(text)
    val first = listOfNotNull(cjk, hangul, latin, otherWord.find(text)).minByOrNull { it.range.first } ?: return null
    val value = first.value.take(64)
    return when (first) {
        cjk -> DictionaryTerm(
            value,
            DictionaryLanguage.Japanese,
            book.takeIf { (it == "zh" || it == "ko") && !kanaLetter.containsMatchIn(value) } ?: "ja",
        )
        hangul -> DictionaryTerm(value, null, "ko")
        latin -> DictionaryTerm(
            first.value.lowercase().replace('’', '\'').replace(spaces, " ").take(64),
            DictionaryLanguage.English,
            book.takeIf { it in latinLanguages } ?: "en",
        )
        else -> DictionaryTerm(value, null, null)
    }
}

/**
 * The language of a chapter written in Japanese, Korean or Chinese script, else null. A few kana do not make a Chinese
 * chapter Japanese, and a handful of kanji (a title, a name) is too little to call a chapter Chinese.
 */
internal fun chapterScriptLanguage(content: String): String? {
    var kana = 0
    var hangul = 0
    var han = 0
    for (char in content) {
        when (char) {
            '・' -> Unit // Also separates names in Chinese.
            in '\u3041'..'\u30FF' -> kana++
            in '\uAC00'..'\uD7A3' -> hangul++
            in '\u3400'..'\u4DBF', in '\u4E00'..'\u9FFF' -> han++
        }
        if (kana + hangul + han >= SCRIPT_SAMPLE) break
    }
    val total = kana + hangul + han
    return when {
        kana > 0 && kana * 10 >= total -> "ja"
        hangul > 0 && hangul * 2 >= total -> "ko"
        han >= MIN_HAN -> "zh"
        else -> null
    }
}

/** [chapterScriptLanguage] per chapter: scroll mode shows several, and a neighbour must not decide for another. */
internal class ChapterScriptHints {
    private val hints = ConcurrentHashMap<Long, String>()

    fun record(chapterId: Long, content: String) {
        val hint = chapterScriptLanguage(content)
        if (hint != null) hints[chapterId] = hint else hints.remove(chapterId)
    }

    fun forChapter(chapterId: Long?): String? = chapterId?.let(hints::get)
}

private const val SCRIPT_SAMPLE = 2000
private const val MIN_HAN = 20

private val englishEndings = listOf(
    "ies" to "y", "ches" to "ch", "shes" to "sh", "xes" to "x", "zes" to "z", "ses" to "s",
    "ves" to "f", "ves" to "fe", "s" to "", "ied" to "y", "ed" to "e", "ed" to "",
    "ing" to "e", "ing" to "", "er" to "e", "er" to "", "est" to "e", "est" to "",
)

internal fun englishDictionaryForms(word: String): List<String> = buildList {
    add(word)
    val last = word.substringAfterLast(' ')
    val prefix = word.dropLast(last.length)
    for ((ending, replacement) in englishEndings) {
        if (!last.endsWith(ending) || last.length - ending.length < 2) continue
        val stem = last.dropLast(ending.length)
        add(prefix + stem + replacement)
        if (replacement.isEmpty() && ending in setOf("ed", "ing", "er", "est") &&
            stem.length > 2 && stem.last() == stem[stem.lastIndex - 1]
        ) {
            add(prefix + stem.dropLast(1))
        }
    }
}.distinct()

private val polite = listOf("ませんでした", "ました", "ません", "ます")
private val godanI = mapOf(
    'い' to 'う', 'き' to 'く', 'ぎ' to 'ぐ', 'し' to 'す', 'ち' to 'つ',
    'に' to 'ぬ', 'び' to 'ぶ', 'み' to 'む', 'り' to 'る',
)
private val godanA = mapOf(
    'わ' to 'う', 'か' to 'く', 'が' to 'ぐ', 'さ' to 'す', 'た' to 'つ',
    'な' to 'ぬ', 'ば' to 'ぶ', 'ま' to 'む', 'ら' to 'る',
)
private val japaneseEndings = listOf(
    "くなかった" to listOf("い"), "くない" to listOf("い"), "かった" to listOf("い"), "くて" to listOf("い"),
    "して" to listOf("する", "す"), "した" to listOf("する", "す"),
    "って" to listOf("う", "つ", "る"), "った" to listOf("う", "つ", "る"),
    "んで" to listOf("ぬ", "ぶ", "む"), "んだ" to listOf("ぬ", "ぶ", "む"),
    "いて" to listOf("く"), "いた" to listOf("く"), "いで" to listOf("ぐ"), "いだ" to listOf("ぐ"),
    "なかった" to listOf("る"), "ない" to listOf("る"), "て" to listOf("る"), "た" to listOf("る"),
)
private val irregularJapanese = mapOf(
    "行った" to "行く",
    "行って" to "行く",
    "来た" to "来る",
    "来て" to "来る",
    "きた" to "くる",
    "きて" to "くる",
    "きました" to "くる",
    "こない" to "くる",
)

internal fun japaneseDictionaryForms(word: String): List<String> = buildList {
    add(word)
    irregularJapanese[word]?.let(::add)
    for ((ending, replacements) in japaneseEndings) {
        if (word.length <= ending.length || !word.endsWith(ending)) continue
        replacements.forEach { add(word.dropLast(ending.length) + it) }
    }
    for ((endings, godan) in listOf(polite to godanI, listOf("なかった", "ない") to godanA)) {
        val ending = endings.firstOrNull { word.endsWith(it) && word.length > it.length } ?: continue
        val stem = word.dropLast(ending.length)
        add(stem + "る")
        if (stem.endsWith('し')) add(stem.dropLast(1) + "する")
        godan[stem.last()]?.let { add(stem.dropLast(1) + it) }
    }
}.distinct()
