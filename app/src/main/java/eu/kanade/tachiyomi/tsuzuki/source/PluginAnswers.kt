package eu.kanade.tachiyomi.tsuzuki.source

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale

/** The text a novel plugin gave for [key]. A JavaScript `null` is no text, and a list becomes "a, b". */
internal fun JsonObject.text(key: String): String? = when (val value = this[key]) {
    is JsonPrimitive -> value.contentOrNull
    is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.joinToString().ifEmpty { null }
    else -> null
}

/**
 * The chapters in the answer for one page of a chapter list. Throws when there is no list: a page that is left out
 * would remove its chapters from the library.
 */
internal fun chaptersOfPage(answer: JsonElement, page: Int): JsonArray =
    answer as? JsonArray
        ?: (answer as? JsonObject)?.get("chapters") as? JsonArray
        ?: throw IllegalStateException("The plugin gave no chapters for page $page")

/** [value] for use between single quotes in JavaScript. */
internal fun escapeJs(value: String): String = value
    .replace("\\", "\\\\")
    .replace("'", "\\'")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")
    .replace("\r", "\\r")
    .replace("\u2028", "\\u2028")
    .replace("\u2029", "\\u2029")

private val AGO = Regex("""(\d+)\s*(sec|min|hour|hr|day|week|month|year)[a-z]*\.?\s+ago""", RegexOption.IGNORE_CASE)
private val DATE_FORMATS = listOf(
    "yyyy-MM-dd",
    "yyyy/MM/dd",
    "MMMM d, yyyy",
    "MMM d, yyyy",
    "d MMMM yyyy",
    "d MMM yyyy",
    "dd/MM/yyyy",
    "MM/dd/yyyy",
)

/** The time a plugin gave for a chapter, or 0 when it can't be read. */
internal fun pluginDate(text: String, now: Long = System.currentTimeMillis()): Long {
    val date = text.trim()
    if (date.isEmpty()) return 0L
    date.toLongOrNull()?.let { number ->
        return when (date.length) {
            10 -> number * 1000
            13 -> number
            else -> 0L
        }
    }
    runCatching { return Instant.parse(date).toEpochMilli() }
    runCatching { return OffsetDateTime.parse(date).toInstant().toEpochMilli() }
    runCatching { return LocalDateTime.parse(date).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }

    AGO.find(date)?.let { match ->
        val amount = match.groupValues[1].toLongOrNull() ?: return 0L
        val minutes = when (match.groupValues[2].lowercase()) {
            "sec" -> return now - amount * 1000
            "min" -> 1
            "hour", "hr" -> 60
            "day" -> 24 * 60
            "week" -> 7 * 24 * 60
            "month" -> 30 * 24 * 60
            else -> 365 * 24 * 60
        }
        return now - amount * minutes * 60_000L
    }

    // Not lenient: "12/25/2025" would be read as the 12th day of month 25.
    return DATE_FORMATS.firstNotNullOfOrNull { format ->
        SimpleDateFormat(format, Locale.US).apply { isLenient = false }.parse(date, ParsePosition(0))?.time
            ?.takeIf { it > 0 }
    } ?: 0L
}
