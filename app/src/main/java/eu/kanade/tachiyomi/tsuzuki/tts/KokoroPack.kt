package eu.kanade.tachiyomi.tsuzuki.tts

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

internal class KokoroPack(
    private val context: Context,
    val kind: KokoroVoicePack = KokoroVoicePack.STANDARD,
    val directory: File = File(context.filesDir, "tts/${kind.id}"),
) {
    private fun files() = context.assets.open(kind.manifestAsset).bufferedReader().use {
        Json.parseToJsonElement(it.readText()).jsonObject.getValue("files").jsonObject
    }

    /** Allowlisted pack files and their expected sizes. */
    fun expectedSizes(): Map<String, Long> = files().mapValues { (_, metadata) ->
        metadata.jsonObject.getValue("size").jsonPrimitive.long
    }

    suspend fun remove() = withContext(Dispatchers.IO) { directory.deleteRecursively() }

    suspend fun isInstalled(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            files().all { (name, metadata) ->
                val file = File(directory, name)
                file.canonicalFile.parentFile == directory.canonicalFile && file.isFile &&
                    file.length() == metadata.jsonObject.getValue("size").jsonPrimitive.long
            }
        }.getOrDefault(false)
    }

    suspend fun verify(directory: File = this.directory): Set<String> = withContext(Dispatchers.IO) {
        require(!File(directory, "espeak-ng-data").exists()) { "Unsupported voice pack" }
        val expected = files()
        require(directory.listFiles().orEmpty().none { it.name !in expected && it.name != MANIFEST })
        expected.forEach { (name, metadata) ->
            val file = File(directory, name)
            require(file.canonicalFile.parentFile == directory.canonicalFile && file.isFile)
            require(file.length() == metadata.jsonObject.getValue("size").jsonPrimitive.long)
            val hash = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    hash.update(buffer, 0, count)
                }
            }
            require(
                hash.digest().joinToString("") { "%02x".format(it) } ==
                    metadata.jsonObject.getValue("sha256").jsonPrimitive.content,
            )
        }
        File(directory, "lexicon-us-en.txt").useLines { lines ->
            lines.map { it.substringBefore(' ') }.toSet()
        }
    }

    companion object {
        /** The standard pack (kept for callers that predate [KokoroVoicePack]). */
        const val NAME = "kokoro-cmu-v1"
        const val MANIFEST = "manifest.json"
    }
}

private val COMBINING_MARKS = Regex("\\p{Mn}+")
private val CURLY_APOSTROPHES = Regex("[\u2018\u2019\u201A\u201B\u02BC\uFF07]")
private val DISCARDED_PUNCTUATION = Regex("[\"\u201C\u201D\u201E\u00AB\u00BB()\\[\\]{}]")
private val DASHES = Regex("\\s*(?:[\u2014\u2015\u2013]|--+|\\s-\\s)\\s*")
private val INNER_HYPHEN = Regex("(?<=\\p{L})-(?=\\p{L})")
private val EDGE_APOSTROPHE = Regex("(?<!\\p{L})'|'(?!\\p{L})")
private val UNSUPPORTED_TEXT = Regex("[0-9@]|https?://|www\\.", RegexOption.IGNORE_CASE)
private val BOUNDARIES = Regex("[ \\t\\r\\n,.!?;:]+")

/**
 * The exact text the native runtime receives, and the text the coverage check inspects. Everything it emits is ASCII
 * letters, apostrophes between letters, digits, spaces and the `, . ! ? ; :` boundaries the checker splits on, so the
 * checker and the native tokenizer see identical input by construction. The mapping was not compared with the runtime
 * source; the on-device listening test is the check.
 */
internal fun kokoroModelText(text: String): String = Normalizer.normalize(spellNumbers(text), Normalizer.Form.NFKD)
    .replace(COMBINING_MARKS, "")
    .replace(CURLY_APOSTROPHES, "'")
    .replace(DISCARDED_PUNCTUATION, " ")
    .replace(DASHES, ", ")
    .replace(INNER_HYPHEN, " ")
    .replace('-', ' ')
    .replace(EDGE_APOSTROPHE, " ")

private val NUMBER = Regex("(?<![\\p{L}\\d.])(\\d{1,3}(?:,\\d{3})+|\\d+)(st|nd|rd|th)?(%)?(?![\\p{L}\\d]|\\.\\d)")
private val ONES = listOf(
    "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
    "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
)
private val TENS = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
private val ORDINAL_WORDS = mapOf(
    "one" to "first", "two" to "second", "three" to "third", "five" to "fifth", "eight" to "eighth",
    "nine" to "ninth", "twelve" to "twelfth",
)

private fun belowThousand(n: Int): String = buildList {
    if (n >= 100) add("${ONES[n / 100]} hundred")
    val rest = n % 100
    when {
        rest == 0 -> Unit
        rest < 20 -> add(ONES[rest])
        else -> add(if (rest % 10 == 0) TENS[rest / 10] else "${TENS[rest / 10]} ${ONES[rest % 10]}")
    }
}.joinToString(" ")

/** English words for [n] (0 until a trillion); four-digit numbers like 1990 read as years. */
internal fun numberWords(n: Long, yearStyle: Boolean = true): String {
    if (n < 20) return ONES[n.toInt()]
    if (yearStyle && (n in 1100..1999 && n % 100 != 0L || n in 2010..2099)) {
        return yearWords(n)
    }
    return cardinal(n)
}

private fun yearWords(n: Long): String {
    val high = (n / 100).toInt()
    val low = (n % 100).toInt()
    return belowThousand(high) + " " + if (low < 10) "oh ${ONES[low]}" else belowThousand(low)
}

private fun cardinal(n: Long): String {
    val parts = mutableListOf<String>()
    var rest = n
    for ((size, name) in listOf(1_000_000_000L to "billion", 1_000_000L to "million", 1_000L to "thousand")) {
        if (rest >= size) {
            parts += belowThousand((rest / size).toInt()) + " " + name
            rest %= size
        }
    }
    if (rest > 0) parts += belowThousand(rest.toInt())
    return parts.joinToString(" ")
}

private fun ordinal(words: String): String {
    val last = words.substringAfterLast(' ')
    val head = words.dropLast(last.length)
    val ordinal = ORDINAL_WORDS[last] ?: if (last.endsWith("y")) last.dropLast(1) + "ieth" else last + "th"
    return head + ordinal
}

private val REGNAL_NUMBER = Regex("(?<=\\p{Lu}\\p{L}{1,30} )(II|III|IV|V|VI|VII|VIII|IX|X|XI|XII|XIII|XIV|XV)\\b")
private val ROMAN = listOf("II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII", "XIV", "XV")

/** The words of [text] the Kokoro pack cannot say, for the log (why a line went to the phone voice). */
internal fun kokoroMissingWords(text: String, words: Set<String>): List<String> =
    kokoroSpokenText(text, words).lowercase(Locale.US).split(BOUNDARIES).filter { it.isNotBlank() && it !in words }

/**
 * Digits as words ("90%" → "ninety percent", "3rd" → "third") and regnal numbers after a name ("Wimbledon III" →
 * "Wimbledon the third"), so those lines stay in the Kokoro voice.
 */
internal fun spellNumbers(text: String): String = REGNAL_NUMBER.replace(text) { match ->
    "the " + ordinal(numberWords(ROMAN.indexOf(match.value) + 2L))
}.let(::spellDigits)

private fun spellDigits(text: String): String = NUMBER.replace(text) { match ->
    val digits = match.groupValues[1].replace(",", "")
    val value = digits.toLongOrNull()?.takeIf { it < 1_000_000_000_000L && digits.length <= 13 }
        ?: return@replace match.value
    var words = numberWords(value, yearStyle = ',' !in match.groupValues[1])
    if (match.groupValues[2].isNotEmpty()) words = ordinal(words)
    if (match.groupValues[3].isNotEmpty()) words += " percent"
    words
}

private val MODEL_WORD = Regex("[A-Za-z']+")

/** [word] (lower case) as two pack words, for made-up compounds like "graycastle" → "gray castle"; else null. */
internal fun splitCompound(word: String, words: Set<String>): Pair<String, String>? {
    if (word.length < 6) return null
    for (cut in 3..word.length - 3) {
        val head = word.substring(0, cut)
        val tail = word.substring(cut)
        if (head in words && tail in words) return head to tail
    }
    return null
}

/**
 * The exact text Kokoro synthesizes: [kokoroModelText] with unknown compound words split into two known ones, so
 * a name like "Graycastle" stays in the Kokoro voice instead of sending its sentence to the phone voice.
 */
internal fun kokoroSpokenText(text: String, words: Set<String>): String =
    MODEL_WORD.replace(kokoroModelText(text)) { match ->
        val word = match.value
        val lower = word.lowercase(Locale.US)
        if (lower in words) return@replace word
        val (head, _) = splitCompound(lower, words) ?: return@replace word
        word.substring(0, head.length) + " " + word.substring(head.length)
    }

private val LEARNABLE = Regex("[a-z][a-z']*")

/** Words of [text] Kokoro cannot say yet but could learn (plain letters; numbers and addresses are handled apart). */
internal fun kokoroUnknownWords(text: String, words: Set<String>): List<String> {
    val normalized = kokoroModelText(text).lowercase(Locale.US)
    if (normalized.any { it.code > 127 } || UNSUPPORTED_TEXT.containsMatchIn(normalized)) return emptyList()
    return kokoroSpokenText(text, words).lowercase(Locale.US).split(BOUNDARIES)
        .filter { it.isNotBlank() && it !in words && LEARNABLE.matches(it) }
}

/** Match the pinned runtime's ASCII space/punctuation boundaries; unsupported text goes to the phone voice. */
internal inline fun isKokoroTextCovered(text: String, vocabulary: () -> Set<String>): Boolean {
    val normalized = kokoroModelText(text).lowercase(Locale.US)
    if (normalized.any { it.code > 127 } || UNSUPPORTED_TEXT.containsMatchIn(normalized)) return false
    val tokens = normalized.split(BOUNDARIES).filter(String::isNotBlank)
    if (tokens.isEmpty()) return false
    val words = vocabulary()
    return tokens.all { it in words || splitCompound(it, words) != null }
}
