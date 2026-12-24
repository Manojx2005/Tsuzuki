package eu.kanade.tachiyomi.tsuzuki.upcoming

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat.NotificationWithIdAndTag
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import eu.kanade.presentation.tsuzuki.anime.SAVED_ANIME_ID
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTracking
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeCatalogueActivity
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entries.anime.model.withUserEdits
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Instant

/** Anime and book ids overlap, so anime reminders have their own preferences, work names and notification tags. */
internal fun upcomingAnimeReminderPreferences(store: PreferenceStore) =
    UpcomingReminderPreferences(store, prefix = "tsz_upcoming_anime")

/** The books' expected-release reminders for library shows; nothing anime is loaded while no reminder is on. */
internal object UpcomingAnimeReminders {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(context: Context, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val store = Injekt.get<PreferenceStore>()
            val preferences = upcomingAnimeReminderPreferences(store)
            var scheduled = emptyMap<Long, Long>()
            combine(preferences.enabled.changes(), TsuzukiAnime.preference(store).changes()) { ids, animeOn ->
                if (animeOn && TsuzukiAnime.supported) ids else emptySet<String>()
            }
                .distinctUntilChanged()
                .flatMapLatest { ids ->
                    if (ids.isEmpty()) {
                        flowOf(emptyMap())
                    } else {
                        observeUpcomingAnime(Injekt.get<AnimeLibraryStore>(), Injekt.get<AnimeTracking>())
                            .map { shows ->
                                shows.filter { it.anime.id.toString() in ids }.associate { it.anime.id to it.time }
                            }
                    }
                }
                .distinctUntilChanged()
                .collect { forecasts ->
                    val now = Clock.System.now()
                    val zone = TimeZone.currentSystemDefault()
                    val desired = forecasts.filter { (id, time) ->
                        shouldScheduleUpcomingRelease(time, preferences.lastNotified(id).get(), now, zone)
                    }
                    if (desired.isEmpty() && scheduled.isEmpty()) return@collect
                    val workManager = WorkManager.getInstance(context)
                    scheduled.forEach { (id, time) ->
                        // An episode that has just aired already has a later date; its reminder may still be waiting
                        // for Android to run it.
                        if (desired[id] != time && time > now.toEpochMilliseconds()) {
                            workManager.cancelUniqueWork(upcomingAnimeWorkName(id, time))
                        }
                    }
                    desired.forEach { (id, time) ->
                        if (scheduled[id] == time) return@forEach
                        val delay = (time - now.toEpochMilliseconds()).coerceAtLeast(0L)
                        val request = OneTimeWorkRequestBuilder<UpcomingAnimeReminderJob>()
                            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                            .setInputData(workDataOf(ANIME_ID to id, FORECAST to time))
                            .build()
                        workManager.enqueueUniqueWork(upcomingAnimeWorkName(id, time), ExistingWorkPolicy.KEEP, request)
                    }
                    scheduled = desired
                }
        }
    }
}

class UpcomingAnimeReminderJob(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = upcomingAnimeDeliveryLock.withLock {
        val id = inputData.getLong(ANIME_ID, -1L)
        val scheduledForecast = inputData.getLong(FORECAST, 0L)
        val preferences = upcomingAnimeReminderPreferences(Injekt.get())
        if (!TsuzukiAnime.enabled || id.toString() !in preferences.enabled.get()) return@withLock Result.success()
        val library = Injekt.get<AnimeLibraryStore>()
        val anime = library.getAnime(id)?.takeIf { it.favorite } ?: return@withLock Result.success()
        val zone = TimeZone.currentSystemDefault()
        // The date as it stood just before the episode was due: afterwards the show's next date is a later one.
        val forecast = upcomingAnime(
            anime = anime,
            airing = Injekt.get<AnimeTracking>().airing.get()[id],
            now = Instant.fromEpochMilliseconds(scheduledForecast - 1),
            zone = zone,
        ) { library.getEpisodes(id).map { it.dateUpload } } ?: return@withLock Result.success()
        val lastNotified = preferences.lastNotified(id)
        if (canPostUpcomingRelease(applicationContext) &&
            shouldDeliverUpcomingRelease(
                forecast.time,
                scheduledForecast,
                lastNotified.get(),
                Clock.System.now(),
                zone,
            )
        ) {
            notifyShow(id, anime.withUserEdits().title)
            lastNotified.set(forecast.time)
        }
        Result.success()
    }

    private fun notifyShow(id: Long, title: String) {
        val context = applicationContext
        val intent = Intent(context, AnimeCatalogueActivity::class.java)
            .setData(Uri.fromParts("tsuzuki", "upcoming-anime-$id", null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(SAVED_ANIME_ID, id)
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = context.notificationBuilder(Notifications.CHANNEL_NEW_CHAPTERS) {
            setSmallIcon(R.drawable.ic_tsuzuki_dots)
            setContentTitle(title)
            setContentText(context.getString(R.string.tsz_anime_more_reminder_message))
            setContentIntent(pending)
            setAutoCancel(true)
            setOnlyAlertOnce(true)
        }.build()
        context.notify(listOf(NotificationWithIdAndTag("upcoming-anime-$id", 0, notification)))
    }
}

private fun upcomingAnimeWorkName(id: Long, forecast: Long) = "tsz-upcoming-anime-$id-$forecast"

private val upcomingAnimeDeliveryLock = Mutex()

private const val ANIME_ID = "anime_id"
private const val FORECAST = "forecast"
