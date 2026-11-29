package eu.kanade.tachiyomi.tsuzuki.tts

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChapter
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.service.getChapterSort
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** The English voices in the pack's `voices.bin` (Kokoro v1.1): 0 Maple (US), 1 Sol (US), 2 Vale (UK). */
internal const val KOKORO_SPEAKERS = 3

internal fun kokoroSpeakerPreference() = Injekt.get<PreferenceStore>().getInt("tsz_kokoro_speaker", 0)

/** Prepare Kokoro audio for every novel chapter that finishes downloading. */
internal fun kokoroPrepareDownloadsPreference() =
    Injekt.get<PreferenceStore>().getBoolean("tsz_kokoro_prepare_downloads", false)

/** NovelDownloadEngine hook: queue the downloaded chapter when "Prepare audio for downloads" and Kokoro are on. */
internal fun prepareKokoroAfterDownload(context: Context, mangaId: Long, chapterId: Long) {
    if (!kokoroPrepareDownloadsPreference().get() || !neuralTtsDebugPreference().get()) return
    KokoroPrepareJob.enqueue(context, mangaId, listOf(chapterId))
}

/** How many chapters after the current one the reader's "Prepare audio" button covers. */
internal const val KOKORO_PREPARE_AHEAD = 3

/** Where a chapter's prepared audio stands, for the reader button and the notification. */
internal data class KokoroPrepareProgress(val chapter: Int, val chapters: Int, val done: Int, val total: Int)

/**
 * Makes and saves the Kokoro audio for chapters ahead of time, so they later play straight from storage with no
 * synthesis wait (owner 2026-11-29). Requests queue one after another; each runs as a foreground job and keeps going
 * when the reader closes. Uses the current read-aloud speed and voice: changing either needs a new preparation.
 */
class KokoroPrepareJob(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo = ForegroundInfo(
        NOTIFICATION_ID,
        notification(null),
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
    )

    private fun notification(progress: KokoroPrepareProgress?) =
        applicationContext.notificationBuilder(Notifications.CHANNEL_DOWNLOADER_PROGRESS) {
            setContentTitle(applicationContext.stringResource(MR.strings.tsz_kokoro_prepare_running))
            if (progress != null) {
                setContentText("${progress.chapter} / ${progress.chapters}")
                setProgress(progress.total.coerceAtLeast(1), progress.done, progress.total == 0)
            }
            setSmallIcon(android.R.drawable.stat_sys_download)
            setOngoing(true)
            setOnlyAlertOnce(true)
        }.build()

    override suspend fun doWork(): Result {
        if (!neuralTtsSupported() || !KokoroPack(applicationContext).isInstalled()) return Result.failure()
        val mangaId = inputData.getLong(KEY_MANGA, -1L)
        val chapterIds = inputData.getLongArray(KEY_CHAPTERS)?.toList().orEmpty()
        val manga = Injekt.get<GetManga>().await(mangaId) ?: return Result.failure()
        val chapters = Injekt.get<GetChapter>().awaitAll(chapterIds)
            .sortedWith(getChapterSort(manga, sortDescending = false))
        if (chapters.isEmpty()) return Result.success()
        setForegroundSafely()
        val source = Injekt.get<SourceManager>().getOrStub(manga.source)
        val speed = Injekt.get<ReaderPreferences>().novelTtsSpeed.get()
        val speaker = kokoroSpeakerPreference().get().coerceIn(0, KOKORO_SPEAKERS - 1)
        val client = KokoroRenderClient(applicationContext)
        var failed = 0
        try {
            chapters.forEachIndexed { index, chapter ->
                val step = index + 1
                report(KokoroPrepareProgress(step, chapters.size, 0, 0))
                val ok = try {
                    val text = chapterSpeechText(applicationContext, manga, chapter, source)
                    if (text.isNullOrBlank()) {
                        false
                    } else {
                        val chunks = TtsChunker.plan(text, forNeural = true, phoneMaxLength = 0).chunks
                        client.render(chunks, speed, speaker) { done, total ->
                            report(KokoroPrepareProgress(step, chapters.size, done, total))
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    logcat(LogPriority.WARN, error) { "Could not prepare audio for chapter ${chapter.id}" }
                    false
                }
                if (!ok) failed++
            }
        } finally {
            client.close()
            applicationContext.cancelNotification(NOTIFICATION_ID)
        }
        return if (failed == 0) Result.success() else Result.failure(workDataOf(KEY_FAILED to failed))
    }

    private fun report(progress: KokoroPrepareProgress) {
        setProgressAsync(
            workDataOf(
                KEY_CHAPTER to progress.chapter,
                KEY_CHAPTER_COUNT to progress.chapters,
                KEY_DONE to progress.done,
                KEY_TOTAL to progress.total,
            ),
        )
        applicationContext.notify(NOTIFICATION_ID, notification(progress))
    }

    companion object {
        private const val TAG = "KokoroPrepareJob"
        private const val NOTIFICATION_ID = -1201
        private const val KEY_MANGA = "manga"
        private const val KEY_CHAPTERS = "chapters"
        private const val KEY_CHAPTER = "chapter"
        private const val KEY_CHAPTER_COUNT = "chapter_count"
        private const val KEY_DONE = "done"
        private const val KEY_TOTAL = "total"
        private const val KEY_FAILED = "failed"

        /** Queue [chapterIds] of [mangaId] after anything already being prepared. */
        fun enqueue(context: Context, mangaId: Long, chapterIds: List<Long>) {
            if (chapterIds.isEmpty() || !neuralTtsSupported()) return
            val request = OneTimeWorkRequestBuilder<KokoroPrepareJob>()
                .addTag(TAG)
                .setInputData(
                    Data.Builder()
                        .putLong(KEY_MANGA, mangaId)
                        .putLongArray(KEY_CHAPTERS, chapterIds.distinct().toLongArray())
                        .build(),
                )
                .build()
            context.workManager.enqueueUniqueWork(TAG, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        /** The reader's button: [chapterId] and the [KOKORO_PREPARE_AHEAD] chapters after it, in reading order. */
        suspend fun enqueueFrom(context: Context, mangaId: Long, chapterId: Long) {
            val manga = Injekt.get<GetManga>().await(mangaId) ?: return
            val ordered = Injekt.get<GetChaptersByMangaId>().await(mangaId, applyScanlatorFilter = true)
                .sortedWith(getChapterSort(manga, sortDescending = false))
            val start = ordered.indexOfFirst { it.id == chapterId }.takeIf { it >= 0 } ?: return
            enqueue(context, mangaId, ordered.drop(start).take(KOKORO_PREPARE_AHEAD + 1).map { it.id })
        }

        fun cancel(context: Context) {
            context.workManager.cancelUniqueWork(TAG)
        }

        /** The running preparation, or null when nothing is being prepared. */
        internal fun progress(context: Context): Flow<KokoroPrepareProgress?> =
            context.workManager.getWorkInfosForUniqueWorkFlow(TAG).map { infos ->
                val running = infos.firstOrNull { it.state == WorkInfo.State.RUNNING } ?: run {
                    return@map if (infos.any { it.state == WorkInfo.State.ENQUEUED }) {
                        KokoroPrepareProgress(0, 0, 0, 0)
                    } else {
                        null
                    }
                }
                val data = running.progress
                KokoroPrepareProgress(
                    chapter = data.getInt(KEY_CHAPTER, 0),
                    chapters = data.getInt(KEY_CHAPTER_COUNT, 0),
                    done = data.getInt(KEY_DONE, 0),
                    total = data.getInt(KEY_TOTAL, 0),
                )
            }
    }
}
