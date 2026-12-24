package eu.kanade.tachiyomi.tsuzuki.anime.track

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.parseAs
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.CacheControl
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.track.anime.model.AnimeTrack
import kotlin.math.roundToInt

// Adapted from Aniyomi (Apache-2.0): app/src/main/java/eu/kanade/tachiyomi/data/track/bangumi/BangumiApi.kt
/**
 * Bangumi for anime, on the book tracker's signed-in client. Bangumi takes `ep_status` for books only, so episodes
 * are marked watched one by one through the episode collection, which recounts the entry's progress. It has no start
 * or finish date, no "rewatching" (kept locally while Bangumi says "watching") and no call to remove an entry.
 */
internal class BangumiAnimeApi(
    private val client: OkHttpClient,
    private val json: Json,
    private val base: HttpUrl,
    private val username: () -> String,
) : AnimeTrackerApi {
    override suspend fun search(query: String): List<AnimeTrackSearch> {
        if (query.isBlank()) return emptyList()
        val url = base.newBuilder().addPathSegments("v0/search/subjects").addQueryParameter("limit", "20").build()
        val payload = buildJsonObject {
            put("keyword", query.trim())
            put("sort", "match")
            putJsonObject("filter") {
                putJsonArray("type") { add(TYPE_ANIME) }
            }
        }
        return request<SearchPage>(Request.Builder().url(url).post(payload.toBody()).build()).data.map { subject ->
            AnimeTrackSearch(
                id = subject.id,
                title = subject.title,
                totalEpisodes = subject.eps ?: 0,
                url = "https://bangumi.tv/subject/${subject.id}",
                cover = subject.images?.common,
            )
        }
    }

    override suspend fun entry(track: AnimeTrack): AnimeTrack? {
        val url = base.newBuilder()
            .addPathSegments("v0/users")
            .addPathSegment(username())
            .addPathSegment("collections")
            .addPathSegment(track.remoteId.toString())
            .build()
        val collection = try {
            request<Collection>(GET(url, cache = CacheControl.FORCE_NETWORK))
        } catch (e: HttpException) {
            if (e.code == 404) return null // not on the user's list
            throw e
        }
        val local = AnimeTrackStatus.of(track.syncId, track.status)
        val remote = when (collection.type) {
            1 -> AnimeTrackStatus.PLANNING
            2 -> AnimeTrackStatus.COMPLETED
            // A rewatch is "watching" there: keep it as long as Bangumi still says so.
            3 -> if (local == AnimeTrackStatus.REWATCHING) local else AnimeTrackStatus.WATCHING
            4 -> AnimeTrackStatus.ON_HOLD
            5 -> AnimeTrackStatus.DROPPED
            else -> null
        }
        return track.copy(
            libraryId = track.remoteId,
            title = collection.subject?.title?.ifBlank { null } ?: track.title,
            totalEpisodes = collection.subject?.eps ?: track.totalEpisodes,
            lastEpisodeSeen = (collection.watched ?: 0).toDouble(),
            status = remote?.idFor(track.syncId) ?: track.status,
            score = (collection.rate ?: 0).toDouble(),
            isPrivate = collection.isPrivate,
        )
    }

    override suspend fun update(track: AnimeTrack, edit: AnimeTrackEdit): AnimeTrack {
        val isNew = track.libraryId == null
        val progress = edit.progress?.let { nextAnimeTrackProgress(track, it.toDouble()) }
        val status = edit.status ?: AnimeTrackStatus.PLANNING.takeIf { isNew }
        val score = edit.score?.takeIf(Double::isFinite)?.roundToInt()?.coerceIn(0, 10)
        val changes = buildJsonObject {
            status?.let { put("type", it.bangumiType) }
            score?.let { put("rate", it) }
            edit.isPrivate?.let { put("private", it) }
        }
        var current = track
        // The entry goes first: episodes need it to exist, and a retry after a failed episode call still sees the
        // progress as missing, while a status that failed after the episodes would never be sent again.
        if (changes.isNotEmpty()) {
            val builder = Request.Builder().url(collectionUrl(track.remoteId).build())
            send(if (isNew) builder.post(changes.toBody()) else builder.patch(changes.toBody()))
            current = current.copy(
                libraryId = track.remoteId,
                status = status?.idFor(track.syncId) ?: track.status,
                score = score?.toDouble() ?: track.score,
                isPrivate = edit.isPrivate ?: track.isPrivate,
            )
        }
        if (progress != null) {
            val reached = markWatched(track.remoteId, progress)
            current = current.copy(lastEpisodeSeen = maxOf(track.lastEpisodeSeen, reached))
        }
        return current
    }

    /**
     * Marks the main episodes up to [progress] watched and returns the last episode reached: lower than [progress]
     * when Bangumi doesn't list that many yet. Episodes the user already marked watched or dropped are left alone.
     */
    private suspend fun markWatched(subjectId: Long, progress: Int): Double {
        val due = episodes(subjectId)
            .sortedBy { it.episode.sort ?: 0.0 }
            .mapIndexed { index, item -> (item.episode.ep?.takeIf { it > 0 } ?: (index + 1.0)) to item }
            .filter { (number, _) -> number <= progress }
        due.map { it.second }
            .filter { it.type != EPISODE_WATCHED && it.type != EPISODE_DROPPED }
            .chunked(EPISODES_PER_CALL)
            .forEach { batch ->
                val payload = buildJsonObject {
                    putJsonArray("episode_id") { batch.forEach { add(it.episode.id) } }
                    put("type", EPISODE_WATCHED)
                }
                val url = collectionUrl(subjectId).addPathSegment("episodes").build()
                send(Request.Builder().url(url).patch(payload.toBody()))
            }
        return due.maxOfOrNull { it.first } ?: 0.0
    }

    private suspend fun episodes(subjectId: Long): List<EpisodeState> {
        val found = mutableListOf<EpisodeState>()
        do {
            val url = collectionUrl(subjectId)
                .addPathSegment("episodes")
                .addQueryParameter("episode_type", "0") // main episodes, without specials and openings
                .addQueryParameter("limit", "1000")
                .addQueryParameter("offset", found.size.toString())
                .build()
            val page = request<EpisodePage>(GET(url, cache = CacheControl.FORCE_NETWORK))
            found += page.data
        } while (page.data.isNotEmpty() && found.size < page.total)
        return found
    }

    private fun collectionUrl(subjectId: Long) = base.newBuilder()
        .addPathSegments("v0/users/-/collections")
        .addPathSegment(subjectId.toString())

    /** Bytes, so OkHttp doesn't add a charset: Bangumi gets the same plain JSON type as from the book tracker. */
    private fun JsonObject.toBody() = toString().encodeToByteArray().toRequestBody(JSON_TYPE.toMediaType())

    /** Writes answer without a body. */
    private suspend fun send(request: Request.Builder) = client.newCall(request.build()).awaitSuccess().close()

    private suspend inline fun <reified T> request(request: Request): T = withIOContext {
        with(json) { client.newCall(request).awaitSuccess().parseAs<T>() }
    }

    @Serializable
    private data class SearchPage(val data: List<Subject> = emptyList())

    @Serializable
    private data class Subject(
        val id: Long = 0,
        val name: String = "",
        @SerialName("name_cn") val chineseName: String = "",
        val eps: Long? = null,
        val images: Images? = null,
    ) {
        val title get() = chineseName.ifBlank { name }
    }

    @Serializable
    private data class Images(val common: String? = null)

    @Serializable
    private data class Collection(
        val type: Int? = null,
        val rate: Int? = null,
        @SerialName("ep_status") val watched: Int? = null,
        @SerialName("private") val isPrivate: Boolean = false,
        val subject: Subject? = null,
    )

    @Serializable
    private data class EpisodePage(val total: Int = 0, val data: List<EpisodeState> = emptyList())

    @Serializable
    private data class EpisodeState(val episode: Episode, val type: Int = 0)

    /** [ep] counts within the season; [sort] can go on from the season before. */
    @Serializable
    private data class Episode(val id: Long, val ep: Double? = null, val sort: Double? = null)

    private companion object {
        const val JSON_TYPE = "application/json"
        const val TYPE_ANIME = 2
        const val EPISODE_WATCHED = 2
        const val EPISODE_DROPPED = 3
        const val EPISODES_PER_CALL = 100
    }
}

/** Bangumi's collection types; it has no "rewatching", which is sent as "watching". */
internal val AnimeTrackStatus.bangumiType: Int
    get() = when (this) {
        AnimeTrackStatus.PLANNING -> 1
        AnimeTrackStatus.COMPLETED -> 2
        AnimeTrackStatus.WATCHING, AnimeTrackStatus.REWATCHING -> 3
        AnimeTrackStatus.ON_HOLD -> 4
        AnimeTrackStatus.DROPPED -> 5
    }
