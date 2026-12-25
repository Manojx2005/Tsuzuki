package eu.kanade.tachiyomi.tsuzuki.anime

import android.content.Context
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.model.AnimeUpdateStrategy
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.tsuzuki.anime.local.LocalAnimeSource
import eu.kanade.tachiyomi.tsuzuki.error.NoEpisodesException
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.createFileInCacheDir
import eu.kanade.tachiyomi.util.system.isConnectedToWifi
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.editedAnimeTitle
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_CHARGING
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_NETWORK_NOT_METERED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_ONLY_ON_WIFI
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_HAS_UNREAD
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_READ
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_OUTSIDE_RELEASE_PERIOD
import tachiyomi.domain.manga.interactor.FetchInterval
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.NumberFormat
import java.util.concurrent.TimeUnit
import kotlin.time.Clock

internal class AnimeLibraryUpdateJob(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = updateLock.withLock {
        // Left behind if the process died during the last run.
        applicationContext.cancelNotification(PROGRESS_ID)
        if (!TsuzukiAnime.enabled) return Result.success()
        val preferences = Injekt.get<LibraryPreferences>()
        if (DEVICE_ONLY_ON_WIFI in preferences.autoUpdateDeviceRestrictions.get() &&
            !applicationContext.isConnectedToWifi()
        ) {
            return Result.retry()
        }
        val library = Injekt.get<AnimeLibraryStore>()
        val restrictions = preferences.autoUpdateMangaRestrictions.get()
        val skipDays = preferences.skipUpdateTime.get()
        val throttle = preferences.autoUpdateThrottle.get().toLong()
        val fetchDetails = preferences.autoUpdateMetadata.get()
        val zone = TimeZone.currentSystemDefault()
        val now = Clock.System.now()
        val (_, windowEnd) = Injekt.get<FetchInterval>().getWindow(now.toLocalDateTime(zone).date, zone)
        // AP8: "Update shelf" passes one shelf; otherwise every shelf the library update settings allow.
        val shelf = inputData.getLong(SHELF, -1L)
        val shows = if (shelf >= 0) {
            // The stored rows, not the Library's display entries with the user's edits (AP7-EDIT).
            val ids = library.observeLibrary().first().filter {
                shelf in it.shelfIds
            }.mapTo(hashSetOf()) { it.anime.id }
            library.getLibrary().filter { it.id in ids }
        } else {
            showsOnUpdatedShelves(library)
        }
        val airing = Injekt.get<eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking>().airing.get()
        val entries = shows.filter {
            val airingAt = airing[it.id]?.airingAt
            shouldUpdateAnime(it, restrictions, skipDays, now.toEpochMilliseconds(), windowEnd, airingAt)
        }
        if (entries.isEmpty()) return Result.success()
        // Like the book job, a real run stamps the shared "last library update" line shown in Updates.
        preferences.lastUpdatedTimestamp.set(now.toEpochMilliseconds())
        val sources = Injekt.get<AnimeSourceManager>().refresh().associateBy { it.source.id }
        var requested = false
        val failures = mutableListOf<Pair<Anime, String?>>()
        try {
            entries.forEachIndexed { index, show ->
                val source = sources[show.source]
                if (source == null) {
                    // The local folder comes and goes; a missing extension is an error, as for books.
                    if (show.source != LocalAnimeSource.LOCAL_ANIME_SOURCE_ID) failures += show to missingSource(show)
                    return@forEachIndexed
                }
                if (requested) delay(throttle)
                requested = true
                showProgress(show, index, entries.size)
                update(library, source, show, fetchDetails)?.let {
                    failures += show to when (it) {
                        is NoEpisodesException -> applicationContext.getString(R.string.tsz_anime_no_episodes)
                        else -> it.message ?: it.javaClass.simpleName
                    }
                }
            }
        } finally {
            applicationContext.cancelNotification(PROGRESS_ID)
        }
        showErrors(failures)
        Result.success()
    }

    /** Refreshes one show; returns the error when its episodes could not be read. */
    private suspend fun update(
        library: AnimeLibraryStore,
        source: RegisteredAnimeSource,
        show: Anime,
        fetchDetails: Boolean,
    ): Exception? {
        var failure: Exception? = null
        try {
            refreshAndDownloadNew(library, show, source.source.name) {
                library.refresh(source, show.toSourceAnime(), fetchDetails = fetchDetails, favoriteOnly = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not update library anime " + show.id }
            failure = e
        }
        // A6.6: AniList's real next airing time, once per anime per update; a failure keeps the last value.
        try {
            Injekt.get<eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking>().refreshAiring(show.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN) { "Could not read the AniList airing time for anime " + show.id }
        }
        return failure
    }

    private suspend fun showsOnUpdatedShelves(library: AnimeLibraryStore): List<Anime> {
        val shows = library.getLibrary()
        val rules = AnimeShelfRulePreferences(Injekt.get())
        val included = rules.updateIncluded.get()
        val excluded = rules.updateExcluded.get()
        if (included.isEmpty() && excluded.isEmpty()) return shows
        val existing = library.getShelves().mapTo(hashSetOf()) { it.id }
        val shelfIds = library.observeLibrary().first().associate { it.anime.id to it.shelfIds }
        return shows.filter { animeShelfAllowed(shelfIds[it.id].orEmpty(), included, excluded, existing) }
    }

    private suspend fun missingSource(show: Anime): String {
        val name = Injekt.get<AnimeSourceManager>().stub(show.source)?.name ?: show.source.toString()
        return applicationContext.stringResource(MR.strings.source_not_installed, name)
    }

    /** The book library update's progress notification, for the anime half of the update. */
    private fun showProgress(show: Anime, current: Int, total: Int) {
        applicationContext.notify(PROGRESS_ID, Notifications.CHANNEL_LIBRARY_PROGRESS) {
            setSmallIcon(R.drawable.ic_refresh_24dp)
            setOngoing(true)
            setOnlyAlertOnce(true)
            setContentTitle(
                applicationContext.stringResource(
                    MR.strings.notification_updating_progress,
                    NumberFormat.getPercentInstance().format(current.toFloat() / total),
                ),
            )
            if (!Injekt.get<SecurityPreferences>().hideNotificationContent.get()) {
                setContentText(show.memo.editedAnimeTitle(show.title))
            }
            setProgress(total, current, false)
            // Cancelling the scheduled work by id would also end its schedule, so only a manual update offers it.
            if (inputData.keyValueMap.containsKey(SHELF)) {
                addAction(
                    R.drawable.ic_close_24dp,
                    applicationContext.stringResource(MR.strings.action_cancel),
                    applicationContext.workManager.createCancelPendingIntent(id),
                )
            }
        }
    }

    /** How many shows failed; tapping opens the list with the reasons, as for books. */
    private fun showErrors(failures: List<Pair<Anime, String?>>) {
        if (failures.isEmpty()) {
            applicationContext.cancelNotification(ERROR_ID)
            return
        }
        val log = try {
            applicationContext.createFileInCacheDir("tsuzuki_anime_update_errors.txt").apply {
                writeText(animeUpdateErrorLog(failures))
            }.getUriCompat(applicationContext)
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not write the anime update errors" }
            null
        }
        applicationContext.notify(ERROR_ID, Notifications.CHANNEL_LIBRARY_ERROR) {
            setSmallIcon(R.drawable.ic_mihon)
            setContentTitle(applicationContext.getString(R.string.tsz_anime_lib_update_errors, failures.size))
            setPriority(NotificationCompat.PRIORITY_LOW)
            setAutoCancel(true)
            if (log != null) {
                setContentText(applicationContext.stringResource(MR.strings.action_show_errors))
                setContentIntent(NotificationReceiver.openErrorLogPendingActivity(applicationContext, log))
            }
        }
    }

    companion object {
        private const val PERIODIC = "tsuzuki-anime-library-periodic"
        internal const val MANUAL = "tsuzuki-anime-library-manual"
        private val updateLock = Mutex()

        fun setupTask(context: Context, prefInterval: Int? = null, enabled: Boolean = TsuzukiAnime.enabled) {
            if (!enabled) return
            val preferences = Injekt.get<LibraryPreferences>()
            val interval = prefInterval ?: preferences.autoUpdateInterval.get()
            if (interval <= 0) {
                context.workManager.cancelUniqueWork(PERIODIC)
                return
            }
            val request = PeriodicWorkRequestBuilder<AnimeLibraryUpdateJob>(
                interval.toLong(),
                TimeUnit.HOURS,
                10,
                TimeUnit.MINUTES,
            )
                .setConstraints(libraryUpdateConstraints(preferences.autoUpdateDeviceRestrictions.get()))
                .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.MINUTES)
                .build()
            context.workManager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun cancel(context: Context) {
            context.workManager.cancelUniqueWork(PERIODIC)
            context.workManager.cancelUniqueWork(MANUAL)
        }

        private const val SHELF = "shelf"
        private const val PROGRESS_ID = -208
        private const val ERROR_ID = -209

        /** True while a manual update runs or waits to run: [start] then keeps that one. */
        suspend fun isActive(context: Context): Boolean =
            context.workManager.getWorkInfosForUniqueWorkFlow(MANUAL).first().any { !it.state.isFinished }

        fun start(context: Context, shelfId: Long? = null): Boolean {
            if (!TsuzukiAnime.enabled) return false
            val restrictions = Injekt.get<LibraryPreferences>().autoUpdateDeviceRestrictions.get()
            val request = OneTimeWorkRequestBuilder<AnimeLibraryUpdateJob>()
                .setInputData(workDataOf(SHELF to (shelfId ?: -1L)))
                .setConstraints(libraryUpdateConstraints(restrictions))
                .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.MINUTES)
                .build()
            context.workManager.enqueueUniqueWork(MANUAL, ExistingWorkPolicy.KEEP, request)
            return true
        }
    }
}

/** One block per reason with the shows it hit, like the book library's error log. */
internal fun animeUpdateErrorLog(failures: List<Pair<Anime, String?>>): String =
    failures.groupBy({ it.second.orEmpty() }, { it.first }).entries.joinToString("\n\n") { (reason, shows) ->
        "! $reason\n" + shows.joinToString("\n") { "    - ${it.memo.editedAnimeTitle(it.title)}\n      ${it.url}" }
    } + "\n"

internal fun shouldUpdateAnime(
    show: Anime,
    restrictions: Set<String>,
    skipDays: Int,
    now: Long,
    windowEnd: Long,
    /** AniList's time for the next episode, which is surer than the date worked out from the earlier ones. */
    airingAt: Long? = null,
): Boolean {
    val lastUpdate = show.lastUpdate ?: 0L
    val nextUpdate = minOf(show.nextUpdate ?: 0L, airingAt ?: Long.MAX_VALUE)
    return when {
        !show.favorite || show.fetchType != FetchType.Episodes -> false
        show.updateStrategy == AnimeUpdateStrategy.ONLY_FETCH_ONCE && show.totalCount > 0 -> false
        MANGA_NON_COMPLETED in restrictions && show.status == SAnime.COMPLETED.toLong() -> false
        MANGA_HAS_UNREAD in restrictions && show.seenCount < show.totalCount -> false
        MANGA_NON_READ in restrictions && show.totalCount > 0 && show.seenCount == 0L -> false
        MANGA_OUTSIDE_RELEASE_PERIOD in restrictions && nextUpdate > windowEnd -> false
        skipDays > 0 && lastUpdate > 0 -> now - lastUpdate >= TimeUnit.DAYS.toMillis(skipDays.toLong())
        else -> true
    }
}

private fun libraryUpdateConstraints(restrictions: Set<String>): Constraints {
    val networkType = if (DEVICE_NETWORK_NOT_METERED in restrictions) {
        NetworkType.UNMETERED
    } else {
        NetworkType.CONNECTED
    }
    val networkRequest = NetworkRequest.Builder().apply {
        removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        if (DEVICE_ONLY_ON_WIFI in restrictions) {
            addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        }
        if (DEVICE_NETWORK_NOT_METERED in restrictions) {
            addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }
    }
        .build()
    return Constraints.Builder()
        // 'networkRequest' only applies to Android 9+, otherwise 'networkType' is used
        .setRequiredNetworkRequest(networkRequest, networkType)
        .setRequiresCharging(DEVICE_CHARGING in restrictions)
        .setRequiresBatteryNotLow(true)
        .build()
}
