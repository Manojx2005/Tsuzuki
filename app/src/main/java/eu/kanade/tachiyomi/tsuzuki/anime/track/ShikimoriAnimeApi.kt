package eu.kanade.tachiyomi.tsuzuki.anime.track

import eu.kanade.tachiyomi.network.DELETE
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.jsonMime
import eu.kanade.tachiyomi.network.parseAs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.track.anime.model.AnimeTrack
import kotlin.math.roundToInt

// Adapted from Aniyomi (Apache-2.0): app/src/main/java/eu/kanade/tachiyomi/data/track/shikimori/ShikimoriApi.kt
/**
 * Shikimori for anime, on the book tracker's signed-in client. List entries are written with `POST /v2/user_rates`,
 * which creates or updates by anime; only changed fields are sent. Shikimori has no start or finish date.
 */
internal class ShikimoriAnimeApi(
    private val client: OkHttpClient,
    private val json: Json,
    private val base: HttpUrl,
    private val userId: () -> String,
) : AnimeTrackerApi {
    override val canDelete = true

    override suspend fun search(query: String): List<AnimeTrackSearch> {
        if (query.isBlank()) return emptyList()
        return animes(SEARCH, buildJsonObject { put("query", query.trim()) }).map(Anime::toSearch)
    }

    override suspend fun entry(track: AnimeTrack): AnimeTrack? {
        val anime = animes(ENTRY, buildJsonObject { put("id", track.remoteId.toString()) })
            .firstOrNull { it.id == track.remoteId }
        val rate = anime?.userRate ?: return null
        val media = anime.toSearch()
        return rate.toTrack(
            track.copy(
                title = media.title,
                remoteUrl = media.url,
                totalEpisodes = media.totalEpisodes,
                malId = media.malId ?: track.malId,
            ),
        )
    }

    override suspend fun update(track: AnimeTrack, edit: AnimeTrackEdit): AnimeTrack {
        val isNew = track.libraryId == null
        val progress = edit.progress?.let { nextAnimeTrackProgress(track, it.toDouble()) }
        val status = edit.status ?: AnimeTrackStatus.PLANNING.takeIf { isNew }
        val score = edit.score?.takeIf(Double::isFinite)?.roundToInt()?.coerceIn(0, 10)
        // Shikimori completes an entry itself when the last episode arrives, and counts a finished rewatch only if
        // the status isn't sent along with it.
        val completesItself = !isNew && status == AnimeTrackStatus.COMPLETED &&
            progress != null && progress.toLong() == track.totalEpisodes
        val changes = buildJsonObject {
            progress?.let { put("episodes", it) }
            status?.takeUnless { completesItself }?.let { put("status", it.shikimoriStatus) }
            score?.let { put("score", it) }
        }
        if (changes.isEmpty()) return track

        val payload = buildJsonObject {
            putJsonObject("user_rate") {
                put("user_id", userId())
                put("target_id", track.remoteId)
                put("target_type", "Anime")
                changes.forEach { (key, value) -> put(key, value) }
            }
        }
        val url = base.newBuilder().addPathSegments("v2/user_rates").build().toString()
        val rate = post<UserRate>(url, payload)
        check(rate.id != null) { "Shikimori did not save the anime entry" }
        // The answer wins over what was sent: Shikimori also changes the status or the episodes on its own.
        return rate.toTrack(
            track.copy(
                lastEpisodeSeen = progress?.toDouble() ?: track.lastEpisodeSeen,
                status = status?.idFor(track.syncId) ?: track.status,
                score = score?.toDouble() ?: track.score,
            ),
        )
    }

    override suspend fun delete(track: AnimeTrack) {
        val rateId = track.libraryId ?: return
        val url = base.newBuilder().addPathSegments("v2/user_rates").addPathSegment(rateId.toString()).build()
        try {
            client.newCall(DELETE(url.toString())).awaitSuccess().close()
        } catch (e: HttpException) {
            if (e.code != 404) throw e
        }
    }

    private suspend fun animes(query: String, variables: JsonObject): List<Anime> {
        val payload = buildJsonObject {
            put("query", query)
            put("variables", variables)
        }
        val response = post<JsonObject>(base.newBuilder().addPathSegment("graphql").build().toString(), payload)
        check("errors" !in response) { "Shikimori rejected the anime tracker request" }
        return json.decodeFromJsonElement<AnimePage>(response.getValue("data").jsonObject).animes
    }

    private suspend inline fun <reified T> post(url: String, payload: JsonObject): T = withIOContext {
        with(json) {
            client.newCall(POST(url, body = payload.toString().toRequestBody(jsonMime))).awaitSuccess().parseAs<T>()
        }
    }

    @Serializable
    private data class AnimePage(val animes: List<Anime> = emptyList())

    @Serializable
    private data class Anime(
        val id: Long,
        val malId: Long? = null,
        val name: String,
        val url: String,
        val episodes: Long? = null,
        val poster: Poster? = null,
        val userRate: UserRate? = null,
    ) {
        // `episodes` is 0 while the total is unknown.
        fun toSearch() = AnimeTrackSearch(
            id = id,
            title = name,
            totalEpisodes = episodes ?: 0,
            url = url,
            cover = poster?.mainUrl,
            malId = malId,
        )
    }

    @Serializable
    private data class Poster(val mainUrl: String? = null)

    /** A list entry; its id is the entry's own, not the anime's. */
    @Serializable
    private data class UserRate(
        val id: Long? = null,
        val episodes: Long? = null,
        val status: String? = null,
        val score: Double? = null,
    ) {
        fun toTrack(track: AnimeTrack) = track.copy(
            libraryId = id ?: track.libraryId,
            lastEpisodeSeen = episodes?.toDouble() ?: track.lastEpisodeSeen,
            status = AnimeTrackStatus.entries.firstOrNull { it.shikimoriStatus == status }?.idFor(track.syncId)
                ?: track.status,
            score = score ?: track.score,
        )
    }

    private companion object {
        const val MEDIA = "id malId name url episodes poster { mainUrl }"

        val SEARCH = $$"""
            query($query: String) {
                animes(search: $query, limit: 20) { $${MEDIA} }
            }
        """.trimIndent()

        val ENTRY = $$"""
            query($id: String) {
                animes(ids: $id, limit: 1) { $${MEDIA} userRate { id episodes status score } }
            }
        """.trimIndent()
    }
}

internal val AnimeTrackStatus.shikimoriStatus: String
    get() = when (this) {
        AnimeTrackStatus.WATCHING -> "watching"
        AnimeTrackStatus.COMPLETED -> "completed"
        AnimeTrackStatus.ON_HOLD -> "on_hold"
        AnimeTrackStatus.DROPPED -> "dropped"
        AnimeTrackStatus.PLANNING -> "planned"
        AnimeTrackStatus.REWATCHING -> "rewatching"
    }
