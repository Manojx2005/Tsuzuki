package eu.kanade.tachiyomi.tsuzuki.sourcehealth

import app.cash.sqldelight.async.coroutines.awaitAsList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.tsuzuki.SourceHealthRequest
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import java.time.Instant
import java.time.ZoneId

internal const val SOURCE_HEALTH_DAYS = 7
private const val SLOW_RESPONSE_MILLIS = 1_500L
private const val FAILURES_TO_MARK_DOWN = 2
private const val FAILURE_WINDOW_MILLIS = 24 * 60 * 60 * 1_000L

internal enum class SourceHealthStatus { WORKING, SLOW, DOWN, UNKNOWN }

@Serializable
internal enum class SourceHealthError { HTTP, CLOUDFLARE, TIMEOUT, NETWORK }

@Serializable
internal data class SourceHealthFailure(val at: Long, val kind: SourceHealthError, val httpCode: Int? = null)

internal data class SourceHealthSample(val at: Long, val elapsedMillis: Long, val failure: SourceHealthFailure? = null)

@Serializable
internal data class SourceHealthDay(
    val day: Long,
    val latestAt: Long = 0,
    val down: Boolean = false,
    val successfulRequests: Long = 0,
    val totalMillis: Long = 0,
) {
    val status: SourceHealthStatus
        get() = when {
            down -> SourceHealthStatus.DOWN
            successfulRequests == 0L -> SourceHealthStatus.UNKNOWN
            totalMillis / successfulRequests >= SLOW_RESPONSE_MILLIS -> SourceHealthStatus.SLOW
            else -> SourceHealthStatus.WORKING
        }

    fun add(sample: SourceHealthSample, currentlyDown: Boolean): SourceHealthDay {
        val success = sample.failure == null
        return copy(
            latestAt = maxOf(sample.at, latestAt),
            down = if (sample.at >= latestAt) currentlyDown else down,
            successfulRequests = successfulRequests + if (success) 1 else 0,
            totalMillis = totalMillis + if (success) sample.elapsedMillis else 0,
        )
    }
}

@Serializable
internal data class SourceHealth(
    val lastSuccessAt: Long = 0,
    val lastError: SourceHealthFailure? = null,
    val days: List<SourceHealthDay> = emptyList(),
    val consecutiveFailures: Int = 0,
    val lastObservedAt: Long = 0,
) {
    fun recentDays(today: Long): List<SourceHealthDay?> =
        (today - SOURCE_HEALTH_DAYS + 1..today).map { day -> days.firstOrNull { it.day == day } }

    fun status(today: Long): SourceHealthStatus {
        val observed = recentDays(today).filterNotNull()
        if (observed.lastOrNull()?.down == true) return SourceHealthStatus.DOWN
        val average = averageMillis(today) ?: return SourceHealthStatus.UNKNOWN
        return if (average >= SLOW_RESPONSE_MILLIS) SourceHealthStatus.SLOW else SourceHealthStatus.WORKING
    }

    fun averageMillis(today: Long): Long? {
        val observed = recentDays(today).filterNotNull()
        val successful = observed.sumOf { it.successfulRequests }
        return if (successful > 0) observed.sumOf { it.totalMillis } / successful else null
    }

    fun add(sample: SourceHealthSample, day: Long): SourceHealth {
        val previous = days.firstOrNull { it.day == day } ?: SourceHealthDay(day)
        val mostRecentDay = maxOf(day, days.maxOfOrNull { it.day } ?: day)
        val failures = when {
            sample.at < lastObservedAt -> consecutiveFailures
            sample.failure == null -> 0
            sample.at - lastObservedAt > FAILURE_WINDOW_MILLIS -> 1
            else -> (consecutiveFailures + 1).coerceAtMost(FAILURES_TO_MARK_DOWN)
        }
        val dailyDown = if (sample.at >= lastObservedAt) failures >= FAILURES_TO_MARK_DOWN else previous.down
        val recent = days.filter { it.day != day } + previous.add(sample, dailyDown)
        return copy(
            lastSuccessAt = if (sample.failure == null) maxOf(lastSuccessAt, sample.at) else lastSuccessAt,
            lastError = sample.failure?.takeIf { it.at >= (lastError?.at ?: 0) } ?: lastError,
            days = recent.filter { it.day > mostRecentDay - SOURCE_HEALTH_DAYS },
            consecutiveFailures = failures,
            lastObservedAt = maxOf(lastObservedAt, sample.at),
        )
    }
}

/** One process-wide snapshot; recording updates the same snapshot after the database write. */
internal class SourceHealthStore(
    private val load: suspend () -> Map<SourceHealthRequest, String>,
    private val persist: suspend (SourceHealthRequest, String) -> Unit,
) {
    constructor(database: Database) : this(
        load = {
            database.source_healthQueries.getAll().awaitAsList().associate {
                SourceHealthRequest(it.source_id, it.is_anime != 0L) to it.record
            }
        },
        persist = { key, record ->
            database.source_healthQueries.upsert(key.sourceId, if (key.anime) 1L else 0L, record)
        },
    )

    private val lock = Mutex()
    private var loaded = false
    private val state = MutableStateFlow<Map<SourceHealthRequest, SourceHealth>>(emptyMap())
    val records = state.asStateFlow()

    suspend fun ensureLoaded() = withContext(Dispatchers.IO) { lock.withLock { loadOnce() } }

    suspend fun record(key: SourceHealthRequest, sample: SourceHealthSample, zone: ZoneId = ZoneId.systemDefault()) {
        lock.withLock {
            withContext(Dispatchers.IO) {
                loadOnce()
                val day = Instant.ofEpochMilli(sample.at).atZone(zone).toLocalDate().toEpochDay()
                val record = (state.value[key] ?: SourceHealth()).add(sample, day)
                persist(key, Json.encodeToString(record))
                state.value += key to record
            }
        }
    }

    private suspend fun loadOnce() {
        if (loaded) return
        state.value = load().mapValues { (_, raw) -> decode(raw) }
        loaded = true
    }

    private fun decode(raw: String): SourceHealth = try {
        Json.decodeFromString(raw)
    } catch (_: SerializationException) {
        // Parser exception messages can include the saved JSON; keep it out of logs.
        logcat(LogPriority.WARN) { "Failed to decode saved source health; using an empty record" }
        SourceHealth()
    }
}
