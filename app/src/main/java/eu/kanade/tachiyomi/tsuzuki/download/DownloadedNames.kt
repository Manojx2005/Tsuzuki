package eu.kanade.tachiyomi.tsuzuki.download

import java.security.MessageDigest

/**
 * Rules out chapters that can't be among the downloads of one book, without working out the dozen or so names each
 * could have on disk. With thousands of chapters that took longer than drawing the page of the book.
 *
 * Downloads end in "_" and the first six digits of the MD5 of the chapter's address. When all of [dirNames] do, a
 * chapter with other digits is only there if its own name ends like that. Older downloads have no digits: then nothing
 * is ruled out.
 *
 * Not for use from several threads at once.
 */
internal class DownloadedNames(dirNames: Collection<String>) {
    private val md5 = MessageDigest.getInstance("MD5")
    private val codes = HashSet<Int>(dirNames.size * 2)
    private val allHaveCodes = dirNames.all { dirName ->
        val name = dirName.removeSuffix(".cbz").removeSuffix(".zip")
        val code = name.takeLast(CODE_LENGTH)
        val valid = name.length > CODE_LENGTH && name[name.length - CODE_LENGTH - 1] == '_' && code.all(::isCodeDigit)
        if (valid) codes += code.toInt(16)
        valid
    }

    /** False when the chapter is certainly not downloaded. */
    fun mayContain(chapterName: String, scanlator: String?, url: String): Boolean =
        !allHaveCodes || codeOf(url) in codes || couldEndInCode(chapterName, scanlator)

    private fun codeOf(url: String): Int {
        val digest = md5.digest(url.toByteArray())
        return (digest[0].toInt() and 0xff shl 16) or (digest[1].toInt() and 0xff shl 8) or (digest[2].toInt() and 0xff)
    }

    /** Whether a name without a code could look as if it had one. Says yes when in doubt. */
    private fun couldEndInCode(name: String, scanlator: String?): Boolean {
        // Long names are cut off, which can leave any end. Other characters may be stored as six digits.
        val length = storedLength(name) + (scanlator?.let(::storedLength) ?: 0)
        if (length > MAX_UNCUT_BYTES) return true
        var digits = 0
        for (index in name.indices.reversed()) {
            val char = name[index]
            when {
                char.code >= 0x80 -> return true
                isCodeDigit(char) -> if (++digits == CODE_LENGTH) return true
                // Dots and spaces at the end are left out of the stored name.
                digits == 0 && (char == '.' || char.isWhitespace()) -> Unit
                else -> return false
            }
        }
        return false
    }

    private fun storedLength(text: String): Int = text.sumOf { if (it.code >= 0x80) CODE_LENGTH else 1 }

    private fun isCodeDigit(char: Char) = char in '0'..'9' || char in 'a'..'f'

    private companion object {
        const val CODE_LENGTH = 6

        /** Below every limit that names on disk were ever cut to (DiskUtil), with room for "_" and the code. */
        const val MAX_UNCUT_BYTES = 200
    }
}
