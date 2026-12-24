package eu.kanade.tachiyomi.data.track.shikimori

import eu.kanade.tachiyomi.data.track.shikimori.dto.SMOAuth
import eu.kanade.tachiyomi.data.track.shikimori.dto.isExpired
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SMOAuthTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `an answer without a creation time signs in and counts from now`() {
        val oauth = json.decodeFromString<SMOAuth>(
            """{"access_token":"a","token_type":"Bearer","expires_in":86400,"refresh_token":"r"}""",
        )

        assertFalse(oauth.isExpired())
        // Saved with its time, or each start of the app would renew a login that has run out
        assertEquals(oauth, json.decodeFromString<SMOAuth>(json.encodeToString(oauth)))
        assertTrue("created_at" in json.encodeToString(oauth))
    }

    @Test
    fun `a saved login keeps its own creation time`() {
        val oauth = json.decodeFromString<SMOAuth>(
            """{"access_token":"a","token_type":"Bearer","created_at":1000,"expires_in":86400,"refresh_token":"r"}""",
        )

        assertEquals(1000, oauth.createdAt)
        assertTrue(oauth.isExpired())
    }
}
