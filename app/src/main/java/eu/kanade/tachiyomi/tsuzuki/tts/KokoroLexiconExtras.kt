package eu.kanade.tachiyomi.tsuzuki.tts

/**
 * Pronunciations for words the voice pack's lexicon lacks, so Kokoro keeps reading instead of handing the sentence to
 * the phone voice (owner 2026-11-29: "use kokoro throughout"). Two sources, tried in order:
 * 1. A known base word plus a regular ending: "cheekily" from "cheeky", "convulsed" from "convulse", "Zorian's"
 *    from "Zorian". These are as good as the lexicon itself.
 * 2. Spelling rules for everything else (mostly names, "Zorian" → z ˈ ɔ ɹ i ə n). Approximate, but in the same
 *    voice. Tokens use the pack's alphabet (misaki style: A I O W Y are the diphthongs).
 */
internal object KokoroLexiconExtras {

    /** A lexicon line ("word t o k e n s") for [word] (lower case), or null when nothing sensible can be made. */
    fun entry(word: String, lexicon: (String) -> String?): String? {
        if (word.isEmpty() || word.length > 40 || !word.all { it in 'a'..'z' || it == '\'' }) return null
        // A known base first; then regular endings on a spelled-out stem ("convulsed" → "convulse" + d); then spelling.
        val phonemes = derived(word, lexicon)
            ?: derived(word, { lexicon(it) ?: spelled(it) }, whole = false)
            ?: spelled(word)
            ?: return null
        return "$word $phonemes"
    }

    // ---- 1. Regular endings on a known word ----

    private fun derived(word: String, lexicon: (String) -> String?, whole: Boolean = true): String? {
        if (whole) lexicon(word)?.let { return it }
        if (word.endsWith("'s")) return pronounce(word.dropLast(2), lexicon)?.let { plural(it) }
        if (word.endsWith("s'")) return pronounce(word.dropLast(2), lexicon)?.let { plural(it) }
        if (word.endsWith("ily")) lexicon(word.dropLast(3) + "y")?.let { return it.replaceFinal("i", "ə l i") }
        if (word.endsWith("ly")) lexicon(word.dropLast(2))?.let { return "$it l i" }
        if (word.endsWith("ied")) lexicon(word.dropLast(3) + "y")?.let { return it.replaceFinal("i", "i d") }
        if (word.endsWith("ies")) lexicon(word.dropLast(3) + "y")?.let { return it.replaceFinal("i", "i z") }
        if (word.endsWith("ed") && word.length > 4) {
            val base = undoubled(word, 2, lexicon) ?: lexicon(word.dropLast(1)) ?: lexicon(word.dropLast(2))
            if (base != null) return past(base)
        }
        if (word.endsWith("ing") && word.length > 5) {
            val base = lexicon(word.dropLast(3)) ?: lexicon(word.dropLast(3) + "e") ?: undoubled(word, 3, lexicon)
            if (base != null) return "$base ɪ ŋ"
        }
        if (word.endsWith("es")) lexicon(word.dropLast(2))?.let { return plural(it) }
        if (word.endsWith("s") && !word.endsWith("ss") &&
            word.length > 3
        ) {
            lexicon(word.dropLast(1))?.let { return plural(it) }
        }
        if (word.endsWith("ness")) pronounce(word.dropLast(4), lexicon)?.let { return "$it n ə s" }
        if (word.endsWith("less")) lexicon(word.dropLast(4))?.let { return "$it l ə s" }
        if (word.endsWith("er")) {
            val base = lexicon(word.dropLast(2)) ?: lexicon(word.dropLast(1)) ?: undoubled(word, 2, lexicon)
            if (base != null) return "$base ə ɹ"
        }
        return null
    }

    /** A known word, or a name spelled out (for "Zorian's" when "Zorian" is not in the lexicon). */
    private fun pronounce(word: String, lexicon: (String) -> String?): String? =
        lexicon(word) ?: derived(word, lexicon) ?: spelled(word)

    /** "stopped" → "stop": the base with its doubled last consonant removed. */
    private fun undoubled(word: String, suffix: Int, lexicon: (String) -> String?): String? {
        val stem = word.dropLast(suffix)
        if (stem.length < 3 || stem.last() != stem[stem.length - 2]) return null
        return lexicon(stem.dropLast(1))
    }

    private fun String.replaceFinal(old: String, new: String): String =
        if (endsWith(" $old") || this == old) dropLast(old.length) + new else "$this $new"

    private fun lastSound(phonemes: String) = phonemes.trimEnd().substringAfterLast(' ')

    private val SIBILANTS = setOf("s", "z", "ʃ", "ʒ", "ʧ", "ʤ")
    private val VOICELESS = setOf("p", "t", "k", "f", "θ")

    private fun plural(base: String): String = when (lastSound(base)) {
        in SIBILANTS -> "$base ɪ z"
        in VOICELESS -> "$base s"
        else -> "$base z"
    }

    private fun past(base: String): String = when (lastSound(base)) {
        "t", "d" -> "$base ɪ d"
        in VOICELESS, "s", "ʃ", "ʧ" -> "$base t"
        else -> "$base d"
    }

    // ---- 2. Spelling rules ----

    private val VOWELS = setOf('a', 'e', 'i', 'o', 'u', 'y')

    /** Multi-letter spellings first; each maps to space-separated tokens. */
    private val DIGRAPHS = listOf(
        "tch" to "ʧ", "sch" to "s k",
        "ch" to "ʧ", "sh" to "ʃ", "th" to "θ", "ph" to "f", "ck" to "k", "ng" to "ŋ", "qu" to "k w",
        "zh" to "ʒ", "kh" to "k", "gh" to "ɡ", "wh" to "w", "dg" to "ʤ",
        "ai" to "A", "ay" to "A", "ei" to "A", "ey" to "A", "ee" to "i", "ea" to "i", "ie" to "i",
        "oo" to "u", "ou" to "W", "ow" to "O", "oi" to "Y", "oy" to "Y", "au" to "ɔ", "aw" to "ɔ",
        "eu" to "j u", "ia" to "i ə", "io" to "i O", "ua" to "u ə",
        "ar" to "ɑ ɹ", "or" to "ɔ ɹ", "er" to "ɜ ɹ", "ir" to "ɜ ɹ", "ur" to "ɜ ɹ",
    )
    private val SINGLE = mapOf(
        'a' to "æ", 'e' to "ɛ", 'i' to "ɪ", 'o' to "ɑ", 'u' to "ʌ",
        'b' to "b", 'd' to "d", 'f' to "f", 'g' to "ɡ", 'h' to "h", 'j' to "ʤ", 'k' to "k", 'l' to "l",
        'm' to "m", 'n' to "n", 'p' to "p", 'q' to "k", 'r' to "ɹ", 's' to "s", 't' to "t", 'v' to "v",
        'w' to "w", 'x' to "k s", 'z' to "z",
    )

    /** Rough English reading of an unknown word, stressed on its first vowel. Null for words with no vowel. */
    fun spelled(word: String): String? {
        val letters = word.filter { it in 'a'..'z' }
        if (letters.length < 2 || letters.none { it in VOWELS }) return null
        // A silent final e after a consonant ("Kaine"), unless the word is tiny.
        val text = if (letters.length > 3 && letters.last() == 'e' && letters[letters.length - 2] !in VOWELS) {
            letters.dropLast(1)
        } else {
            letters
        }
        val out = mutableListOf<String>()
        var stressed = false
        var i = 0
        while (i < text.length) {
            val rest = text.substring(i)
            val (spelling, sound) = DIGRAPHS.firstOrNull { rest.startsWith(it.first) }
                ?: single(text, i)
                ?: run {
                    i++
                    continue
                }
            val vowel = spelling.first() in VOWELS && !(spelling.first() == 'y' && i == 0)
            if (vowel && !stressed) {
                out += "ˈ"
                stressed = true
            }
            out += sound.split(' ')
            i += spelling.length
        }
        // An unstressed final "a" is a schwa ("Anna" → æ n ə).
        if (text.endsWith("a") && out.lastOrNull() == "æ" && out.count { it == "ˈ" } == 1 && out.size > 2) {
            out[out.lastIndex] = "ə"
        }
        if (!stressed) return null
        return out.joinToString(" ")
    }

    private fun single(text: String, i: Int): Pair<String, String>? {
        val c = text[i]
        val next = text.getOrNull(i + 1)
        val sound = when (c) {
            'c' -> if (next == 'e' || next == 'i' || next == 'y') "s" else "k"
            'y' -> when {
                i == 0 -> "j"
                i == text.lastIndex -> "i"
                else -> "ɪ"
            }
            else -> SINGLE[c] ?: return null
        }
        return c.toString() to sound
    }
}
