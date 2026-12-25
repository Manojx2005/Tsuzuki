package eu.kanade.tachiyomi.data.download

import android.content.Context
import androidx.core.content.edit
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.source.CatalogueSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * This class is used to persist active downloads across application restarts.
 */
class DownloadStore(
    context: Context,
    private val sourceManager: SourceManager = Injekt.get(),
    private val json: Json = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val getChapter: GetChapter = Injekt.get(),
    private val sourceWait: Duration = SOURCE_WAIT,
) {

    /**
     * Preference file where active downloads are stored.
     */
    private val preferences = context.getSharedPreferences("active_downloads", Context.MODE_PRIVATE)

    /**
     * Counter used to keep the queue order.
     */
    private var counter = 0

    /**
     * Adds a list of downloads to the store.
     *
     * @param downloads the list of downloads to add.
     */
    fun addAll(downloads: List<Download>) {
        preferences.edit {
            downloads.forEach { putString(getKey(it), serialize(it)) }
        }
    }

    /**
     * Removes a download from the store.
     *
     * @param download the download to remove.
     */
    fun remove(download: Download) {
        preferences.edit {
            remove(getKey(download))
        }
    }

    /**
     * Removes a list of downloads from the store.
     *
     * @param downloads the download to remove.
     */
    fun removeAll(downloads: List<Download>) {
        preferences.edit {
            downloads.forEach { remove(getKey(it)) }
        }
    }

    /**
     * Removes all the downloads from the store.
     */
    fun clear() {
        preferences.edit {
            clear()
        }
    }

    /**
     * Returns the preference's key for the given download.
     *
     * @param download the download.
     */
    private fun getKey(download: Download): String {
        return download.chapterId.toString()
    }

    /**
     * Returns the list of downloads to restore. It should be called in a background thread.
     */
    fun restore(): List<Download> {
        val objs = preferences.all
            .mapNotNull { it.value as? String }
            .mapNotNull { deserialize(it) }
            .sortedBy { it.order }

        // Tsuzuki: entries that stay in the store keep their place before the ones added from now on
        counter = maxOf(counter, (objs.lastOrNull()?.order ?: -1) + 1)
        val gone = mutableListOf<Long>()

        val downloads = mutableListOf<Download>()
        if (objs.isNotEmpty()) {
            val cachedManga = mutableMapOf<Long, Manga?>()
            val cachedSources = mutableMapOf<Long, CatalogueSource?>()
            for ((mangaId, chapterId) in objs) {
                val manga = cachedManga.getOrPut(mangaId) {
                    runBlocking { getManga.await(mangaId) }
                }
                if (manga == null) {
                    gone += chapterId
                    continue
                }
                val source = cachedSources.getOrPut(manga.source) { awaitSource(manga.source) }
                if (source == null) {
                    logcat(LogPriority.WARN) {
                        "Keeping queued chapter $chapterId for later: source ${manga.source} isn't loaded"
                    }
                    continue
                }
                val chapter = runBlocking { getChapter.await(chapterId) }
                if (chapter == null) {
                    gone += chapterId
                    continue
                }
                downloads.add(
                    Download.from(manga = manga, chapter = chapter, source = source),
                )
            }
        }

        // Tsuzuki: only what no longer exists goes. Clearing the store here also dropped the chapters queued while
        // this waited for the sources, and those of a source that isn't loaded this time.
        preferences.edit { gone.forEach { remove(it.toString()) } }
        return downloads
    }

    /**
     * Tsuzuki: the source manager reports ready a moment before installed extensions reach it, so a source missing
     * at restore gets a few seconds to appear. Its chapters stay in the store until it is there.
     */
    private fun awaitSource(sourceId: Long): CatalogueSource? {
        (sourceManager.get(sourceId) as? CatalogueSource)?.let { return it }
        return runBlocking {
            withTimeoutOrNull(sourceWait) {
                sourceManager.sources
                    .mapNotNull { sources -> sources.find { it.id == sourceId } as? CatalogueSource }
                    .first()
            }
        }
    }

    /**
     * Converts a download to a string.
     *
     * @param download the download to serialize.
     */
    private fun serialize(download: Download): String {
        val obj = DownloadObject(download.mangaId, download.chapterId, counter++)
        return json.encodeToString(obj)
    }

    /**
     * Restore a download from a string.
     *
     * @param string the download as string.
     */
    private fun deserialize(string: String): DownloadObject? {
        return try {
            json.decodeFromString<DownloadObject>(string)
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * Class used for download serialization
 *
 * @param mangaId the id of the manga.
 * @param chapterId the id of the chapter.
 * @param order the order of the download in the queue.
 */
@Serializable
private data class DownloadObject(val mangaId: Long, val chapterId: Long, val order: Int)

private val SOURCE_WAIT = 10.seconds
