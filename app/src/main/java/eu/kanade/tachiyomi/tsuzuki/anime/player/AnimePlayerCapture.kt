package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.os.SystemClock
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeCustomCover
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimePlayback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

internal fun AnimePlayerModel.capturePreview(closing: Boolean = false) {
    if (!initialized || !attached || state.value.loading || state.value.failed) return
    if ((request as? AnimePlayback.Request.Episode)?.track != true) return
    val current = state.value
    val episode = current.episode ?: return
    if (!previewGate.acquire(
            episode.id,
            current.position,
            SystemClock.elapsedRealtime(),
            closing,
            basePreferences.incognitoMode.get(),
        )
    ) {
        return
    }
    val generation = frames.generation(episode.animeId)
    val raw = try {
        backend.capturePreview()
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Could not request anime preview capture" }
        null
    } ?: return
    val sequence = frames.captureSequence(episode.id)
    processScope.launch(Dispatchers.IO) {
        try {
            frames.accept(episode.animeId, episode.id, raw, generation, sequence) {
                !basePreferences.incognitoMode.get()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not save anime preview capture" }
        }
    }
}

/** A6.7: save the frame on screen to Pictures/Tsuzuki; not offered while the resume cover is still up. */
internal fun AnimePlayerModel.saveScreenshot(asCover: Boolean = false) {
    val current = state.value
    val episode = current.episode
    val failure = if (asCover) AnimeScreenshotResult.CoverFailed else AnimeScreenshotResult.Failed
    if (!initialized || !attached || current.loading || current.failed || !current.revealed || episode == null) {
        screenshotResults.tryEmit(failure)
        return
    }
    val raw =
        File(
            File(context.cacheDir, "anime-screenshots").apply {
                mkdirs()
            },
            "shot-${java.util.UUID.randomUUID()}.png",
        )
    val requested = try {
        backend.captureScreenshot(raw)
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Could not request an anime screenshot" }
        false
    }
    if (!requested) {
        raw.delete()
        screenshotResults.tryEmit(failure)
        return
    }
    val name = animeScreenshotName(current.title, episode.episodeNumber, episode.name, current.position)
    processScope.launch(Dispatchers.IO) {
        val result = try {
            if (!awaitCompletePng(raw)) {
                failure
            } else if (asCover) {
                val url = AnimeCustomCover.set(context, episode.animeId, raw)
                mutableState.update { if (it.episode?.animeId == episode.animeId) it.copy(coverUrl = url) else it }
                AnimeScreenshotResult.CoverUpdated
            } else {
                val image = eu.kanade.tachiyomi.data.saver.Image.Page(
                    inputStream = { raw.inputStream() },
                    name = name,
                    location = eu.kanade.tachiyomi.data.saver.Location.Pictures.create(),
                )
                AnimeScreenshotResult.Saved(Injekt.get<eu.kanade.tachiyomi.data.saver.ImageSaver>().save(image))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) { "Could not save an anime screenshot" }
            failure
        } finally {
            raw.delete()
        }
        screenshotResults.tryEmit(result)
    }
}
