package eu.kanade.tachiyomi.data.track.anilist.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ALOAuth(
    @SerialName("access_token")
    val accessToken: String,
    @SerialName("token_type")
    val tokenType: String,
    val expires: Long,
    @SerialName("expires_in")
    val expiresIn: Long,
)

/** A minute early, so that a request does not run out on its way. Old logins can have the time in seconds. */
fun ALOAuth.isExpired(now: Long = System.currentTimeMillis()): Boolean {
    val expiresAt = if (expires < 100_000_000_000) expires * 1000 else expires
    return now > expiresAt - 60_000
}
