package eu.kanade.tachiyomi.data.track.hikka

import eu.kanade.tachiyomi.data.track.hikka.dto.HKRead
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Test

class HikkaUntrackedFieldsTest {

    private val entry = HKRead(
        reference = "",
        note = "My favourite",
        updated = 0,
        created = 0,
        status = "reading",
        chapters = 12,
        volumes = 3,
        rereads = 0,
        score = 0,
    )

    @Test
    fun `an update sends back the note and the volumes`() {
        buildJsonObject { putUntracked(entry) } shouldBe buildJsonObject {
            put("note", "My favourite")
            put("volumes", 3)
        }
    }

    @Test
    fun `a new entry starts without them`() {
        buildJsonObject { putUntracked(null) } shouldBe buildJsonObject {
            put("note", "")
            put("volumes", 0)
        }
    }
}
