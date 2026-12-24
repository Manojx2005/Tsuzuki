package eu.kanade.tachiyomi.tsuzuki.anime.track

import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import tachiyomi.domain.track.anime.model.AnimeTrack

class ShikimoriBangumiAnimeApiTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val sent = mutableListOf<Request>()

    // Shikimori

    @Test
    fun shikimoriSearchAsksForAnimeAndReadsUnknownTotals() = runBlocking {
        val api = shikimori(
            200 to """
                {"data":{"animes":[
                  {"id":"31","malId":"31","name":"Title","url":"https://shikimori.io/animes/31","episodes":12,
                   "poster":{"mainUrl":"https://example.com/31.webp"}},
                  {"id":"32","malId":null,"name":"Airing","url":"https://shikimori.io/animes/32","episodes":0,
                   "poster":null}]}}
            """,
        )
        val results = api.search(" Title ")

        val request = sent.single()
        assertEquals("POST", request.method)
        assertEquals("/api/graphql", request.url.encodedPath)
        assertTrue("animes(search:" in request.jsonBody().text("query"))
        assertEquals("Title", request.jsonBody().getValue("variables").jsonObject.text("query"))
        assertEquals(listOf(31L, 32L), results.map { it.id })
        assertEquals(12L, results[0].totalEpisodes)
        assertEquals(31L, results[0].malId)
        assertEquals("https://example.com/31.webp", results[0].cover)
        assertEquals(0L, results[1].totalEpisodes)
        assertNull(results[1].malId)
    }

    @Test
    fun shikimoriEntryKeepsTheAnimeIdApartFromTheListEntryId() = runBlocking {
        val api = shikimori(
            200 to """
                {"data":{"animes":[{"id":"31","malId":"31","name":"New title","url":"https://shikimori.io/animes/31",
                  "episodes":12,"userRate":{"id":"900","episodes":7,"status":"rewatching","score":9}}]}}
            """,
        )
        val entry = checkNotNull(api.entry(track(SHIKIMORI_ID)))
        assertEquals("31", sent.single().jsonBody().getValue("variables").jsonObject.text("id"))
        assertEquals(31L, entry.remoteId)
        assertEquals(900L, entry.libraryId)
        assertEquals("New title", entry.title)
        assertEquals(7.0, entry.lastEpisodeSeen)
        assertEquals(12L, entry.totalEpisodes)
        assertEquals(9.0, entry.score)
        assertEquals(AnimeTrackStatus.REWATCHING, statusOf(entry))
    }

    @Test
    fun shikimoriEntryIsNullWhenTheAnimeIsNotOnTheList() = runBlocking {
        val api = shikimori(
            200 to """{"data":{"animes":[{"id":"31","name":"T","url":"u","episodes":12,"userRate":null}]}}""",
            200 to """{"data":{"animes":[]}}""",
        )
        assertNull(api.entry(track(SHIKIMORI_ID)))
        assertNull(api.entry(track(SHIKIMORI_ID)))
    }

    @Test
    fun shikimoriCreatesAnAnimeEntry() = runBlocking {
        val api = shikimori(201 to """{"id":900,"episodes":0,"status":"planned","score":0}""")
        val created = api.update(track(SHIKIMORI_ID), AnimeTrackEdit(status = AnimeTrackStatus.PLANNING))

        val request = sent.single()
        assertEquals("POST", request.method)
        assertEquals("/api/v2/user_rates", request.url.encodedPath)
        val rate = request.jsonBody().getValue("user_rate").jsonObject
        assertEquals(setOf("user_id", "target_id", "target_type", "status"), rate.keys)
        assertEquals("42", rate.text("user_id"))
        assertEquals("31", rate.text("target_id"))
        assertEquals("Anime", rate.text("target_type"))
        assertEquals("planned", rate.text("status"))
        assertEquals(900L, created.libraryId)
        assertEquals(31L, created.remoteId)
        assertEquals(AnimeTrackStatus.PLANNING, statusOf(created))
    }

    @Test
    fun shikimoriSendsOnlyChangesAndNeverLowerProgress() = runBlocking {
        val api = shikimori(200 to """{"id":900,"episodes":7,"status":"watching","score":8}""")
        val linked = track(SHIKIMORI_ID).copy(libraryId = 900, lastEpisodeSeen = 7.0, totalEpisodes = 12)

        assertEquals(linked, api.update(linked, AnimeTrackEdit(progress = 5)))
        assertTrue(sent.isEmpty())

        val scored = api.update(linked, AnimeTrackEdit(progress = 5, score = 8.0))
        val rate = sent.single().jsonBody().getValue("user_rate").jsonObject
        assertEquals(setOf("user_id", "target_id", "target_type", "score"), rate.keys)
        assertEquals("8", rate.text("score"))
        assertEquals(7.0, scored.lastEpisodeSeen)
    }

    @Test
    fun shikimoriCompletesTheLastEpisodeItself() = runBlocking {
        val api = shikimori(200 to """{"id":900,"episodes":12,"status":"completed","score":0,"rewatches":1}""")
        val linked = track(SHIKIMORI_ID, AnimeTrackStatus.REWATCHING)
            .copy(libraryId = 900, lastEpisodeSeen = 11.0, totalEpisodes = 12)

        val done = api.update(linked, checkNotNull(watchedAnimeEdit(linked, 12.0)))
        val rate = sent.single().jsonBody().getValue("user_rate").jsonObject
        assertEquals("12", rate.text("episodes"))
        assertFalse("status" in rate)
        assertEquals(AnimeTrackStatus.COMPLETED, statusOf(done))
    }

    @Test
    fun shikimoriDeletesTheListEntry() = runBlocking {
        val api = shikimori(204 to "", 404 to "")
        val linked = track(SHIKIMORI_ID).copy(libraryId = 900)
        api.delete(linked)
        api.delete(linked) // already gone
        assertEquals(listOf("DELETE", "DELETE"), sent.map { it.method })
        assertEquals("/api/v2/user_rates/900", sent.first().url.encodedPath)
    }

    // Bangumi

    @Test
    fun bangumiSearchFiltersAnimeAndPrefersTheChineseTitle() = runBlocking {
        val api = bangumi(
            200 to """
                {"total":2,"limit":20,"offset":0,"data":[
                  {"id":31,"name":"Original","name_cn":"中文","eps":12,"images":{"common":"https://example.com/31.jpg"}},
                  {"id":32,"name":"Only name","name_cn":"","platform":"TV"}]}
            """,
        )
        val results = api.search("Title")

        val request = sent.single()
        assertEquals("POST", request.method)
        assertEquals("/v0/search/subjects", request.url.encodedPath)
        assertEquals("20", request.url.queryParameter("limit"))
        assertEquals("application/json", request.body?.contentType().toString())
        val filter = request.jsonBody().getValue("filter").jsonObject
        assertEquals(listOf("2"), filter.getValue("type").jsonArray.map { it.jsonPrimitive.content })
        assertEquals(listOf("中文", "Only name"), results.map { it.title })
        assertEquals(listOf(12L, 0L), results.map { it.totalEpisodes })
        assertEquals("https://bangumi.tv/subject/31", results[0].url)
        assertNull(results[0].malId)
    }

    @Test
    fun bangumiReadsTheUsersCollection() = runBlocking {
        val api = bangumi(
            200 to """
                {"type":4,"rate":9,"ep_status":7,"private":true,"subject":{"id":31,"name":"New","name_cn":"","eps":12}}
            """,
        )
        val entry = checkNotNull(api.entry(track(BANGUMI_ID).copy(malId = 15)))
        assertEquals("/v0/users/user%20name/collections/31", sent.single().url.encodedPath)
        assertEquals("New", entry.title)
        assertEquals(AnimeTrackStatus.ON_HOLD, statusOf(entry))
        assertEquals(7.0, entry.lastEpisodeSeen)
        assertEquals(12L, entry.totalEpisodes)
        assertEquals(9.0, entry.score)
        assertTrue(entry.isPrivate)
        assertEquals(15L, entry.malId)
    }

    @Test
    fun bangumiEntryIsNullOnlyWhenTheSubjectIsNotCollected() = runBlocking {
        val api = bangumi(404 to "{}", 500 to "{}")
        assertNull(api.entry(track(BANGUMI_ID)))
        try {
            api.entry(track(BANGUMI_ID))
            fail<Unit>("A server error must not read as a missing entry")
        } catch (e: HttpException) {
            assertEquals(500, e.code)
        }
    }

    @Test
    fun bangumiKeepsARewatchWhileTheServiceSaysWatching() = runBlocking {
        val api = bangumi(200 to """{"type":3,"ep_status":12}""", 200 to """{"type":2,"ep_status":12}""")
        val rewatching = track(BANGUMI_ID, AnimeTrackStatus.REWATCHING).copy(libraryId = 31, totalEpisodes = 12)
        assertEquals(AnimeTrackStatus.REWATCHING, statusOf(checkNotNull(api.entry(rewatching))))
        assertEquals(AnimeTrackStatus.COMPLETED, statusOf(checkNotNull(api.entry(rewatching))))
    }

    @Test
    fun bangumiCreatesThenUpdatesTheCollection() = runBlocking {
        val api = bangumi(202 to "", 204 to "")
        val created = api.update(
            track(BANGUMI_ID),
            AnimeTrackEdit(status = AnimeTrackStatus.PLANNING, isPrivate = true),
        )
        assertEquals("POST", sent[0].method)
        assertEquals("/v0/users/-/collections/31", sent[0].url.encodedPath)
        assertEquals("""{"type":1,"private":true}""", sent[0].jsonBody().toString())
        assertEquals(31L, created.libraryId)
        assertTrue(created.isPrivate)

        val scored = api.update(created, AnimeTrackEdit(score = 8.0))
        assertEquals("PATCH", sent[1].method)
        assertEquals("""{"rate":8}""", sent[1].jsonBody().toString())
        assertEquals(8.0, scored.score)
        assertEquals(AnimeTrackStatus.PLANNING, statusOf(scored))
    }

    @Test
    fun bangumiMarksEpisodesAfterTheStatusAndLeavesSettledOnesAlone() = runBlocking {
        // A second season: `sort` goes on from the first, `ep` counts from 1. The list arrives in two pages.
        val api = bangumi(
            204 to "",
            200 to """
                {"total":4,"data":[{"episode":{"id":101,"ep":1,"sort":13},"type":2},
                  {"episode":{"id":102,"ep":2,"sort":14},"type":0}]}
            """,
            200 to """
                {"total":4,"data":[{"episode":{"id":103,"ep":3,"sort":15},"type":3},
                  {"episode":{"id":104,"ep":4,"sort":16},"type":1}]}
            """,
            204 to "",
        )
        val linked = track(BANGUMI_ID, AnimeTrackStatus.WATCHING)
            .copy(libraryId = 31, lastEpisodeSeen = 1.0, totalEpisodes = 4)
        val done = api.update(linked, checkNotNull(watchedAnimeEdit(linked, 4.0)))

        assertEquals(listOf("PATCH", "GET", "GET", "PATCH"), sent.map { it.method })
        assertEquals("""{"type":2}""", sent[0].jsonBody().toString())
        assertEquals("/v0/users/-/collections/31/episodes", sent[1].url.encodedPath)
        assertEquals("0", sent[1].url.queryParameter("episode_type"))
        assertEquals(listOf("0", "2"), sent.subList(1, 3).map { it.url.queryParameter("offset") })
        assertEquals("/v0/users/-/collections/31/episodes", sent[3].url.encodedPath)
        assertEquals("""{"episode_id":[102,104],"type":2}""", sent[3].jsonBody().toString())
        assertEquals(4.0, done.lastEpisodeSeen)
        assertEquals(AnimeTrackStatus.COMPLETED, statusOf(done))
    }

    @Test
    fun bangumiReportsOnlyTheEpisodesItLists() = runBlocking {
        val api = bangumi(200 to """{"total":0,"data":[]}""")
        val linked = track(BANGUMI_ID, AnimeTrackStatus.WATCHING).copy(libraryId = 31, lastEpisodeSeen = 1.0)
        assertEquals(1.0, api.update(linked, AnimeTrackEdit(progress = 3)).lastEpisodeSeen)
        assertEquals(1, sent.size)
    }

    // Shared rules

    @Test
    fun statusesSurviveARoundTripInBothServices() {
        for (service in listOf(SHIKIMORI_ID, BANGUMI_ID)) {
            for (status in AnimeTrackStatus.entries) {
                assertEquals(status, AnimeTrackStatus.of(service, status.idFor(service)))
            }
        }
        // Aniyomi's stored numbers.
        assertEquals(5L, AnimeTrackStatus.PLANNING.idFor(SHIKIMORI_ID))
        assertEquals(1L, AnimeTrackStatus.PLANNING.idFor(BANGUMI_ID))
        assertEquals(3L, AnimeTrackStatus.WATCHING.idFor(BANGUMI_ID))
        assertEquals(3, AnimeTrackStatus.REWATCHING.bangumiType)
        assertEquals("rewatching", AnimeTrackStatus.REWATCHING.shikimoriStatus)
    }

    private fun statusOf(track: AnimeTrack) = AnimeTrackStatus.of(track.syncId, track.status)

    private fun track(service: Long, status: AnimeTrackStatus? = null) = AnimeTrack(
        animeId = 1,
        syncId = service,
        remoteId = 31,
        title = "Title",
        remoteUrl = "https://example.com",
        status = status?.idFor(service) ?: 0,
    )

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun Request.jsonBody() = json.parseToJsonElement(
        Buffer().also { checkNotNull(body).writeTo(it) }.readUtf8(),
    ).jsonObject

    private fun shikimori(vararg answers: Pair<Int, String>) =
        ShikimoriAnimeApi(answering(*answers), json, "https://shikimori.io/api".toHttpUrl()) { "42" }

    private fun bangumi(vararg answers: Pair<Int, String>) =
        BangumiAnimeApi(answering(*answers), json, "https://api.bgm.tv".toHttpUrl()) { "user name" }

    /** Records every request and gives the answers in order; nothing reaches the network. */
    private fun answering(vararg answers: Pair<Int, String>): OkHttpClient {
        val left = ArrayDeque(answers.toList())
        return OkHttpClient.Builder().addInterceptor { chain ->
            sent += chain.request()
            val (code, body) = left.removeFirst()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("Answer")
                .body(body.trimIndent().toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
    }
}
