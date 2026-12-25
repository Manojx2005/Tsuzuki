package eu.kanade.tachiyomi.tsuzuki.track

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** What a person wrote about a novel on NovelUpdates. */
internal data class NovelUpdatesNotes(val notes: String, val tags: String)

/**
 * The notes in an answer of NovelUpdates, or null when it is something else, such as a login page. That is not the same
 * as empty notes: saving over them would delete what the person wrote. A blank answer or "0" is a novel without notes;
 * it can also mean that the login ran out, but then the site doesn't save anything either.
 */
internal fun readNovelUpdatesNotes(answer: String): NovelUpdatesNotes? {
    if (answer.isBlank() || answer.trim() == "0") return NovelUpdatesNotes("", "")
    // The site may put a "0" behind the object.
    val cleaned = answer.trim().replace(Regex("}\\s*0+$"), "}")
    val fields = runCatching { Json.parseToJsonElement(cleaned) }.getOrNull() as? JsonObject ?: return null
    fun text(key: String) = (fields[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
    return NovelUpdatesNotes(notes = text("notes"), tags = text("tags"))
}
