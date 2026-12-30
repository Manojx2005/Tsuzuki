package eu.kanade.domain.track.store

import android.content.Context
import androidx.core.content.edit
import eu.kanade.tachiyomi.tsuzuki.track.ReadDays
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

class DelayedTrackingStore(context: Context) {

    /**
     * Preference file where queued tracking updates are stored.
     */
    private val preferences = context.getSharedPreferences("tracking_queue", Context.MODE_PRIVATE)

    fun add(trackId: Long, lastChapterRead: Double, now: Long = System.currentTimeMillis()) {
        val previousLastChapterRead = preferences.getFloat(trackId.toString(), 0f)
        if (lastChapterRead > previousLastChapterRead) {
            logcat(LogPriority.DEBUG) { "Queuing track item: $trackId, last chapter read: $lastChapterRead" }
            preferences.edit {
                if (!preferences.contains(trackId.toString())) putLong(firstRead(trackId), now)
                putLong(lastRead(trackId), now)
                putFloat(trackId.toString(), lastChapterRead.toFloat())
            }
        }
    }

    /** When the chapters waiting up to [chapterNumber] were read; now, when none are. */
    fun readDays(trackId: Long, chapterNumber: Double, now: Long = System.currentTimeMillis()): ReadDays {
        val waiting = preferences.getFloat(trackId.toString(), 0f)
        return ReadDays(
            first = preferences.getLong(firstRead(trackId), now),
            last = if (waiting == chapterNumber.toFloat()) preferences.getLong(lastRead(trackId), now) else now,
        )
    }

    fun remove(trackId: Long) {
        preferences.edit {
            remove(trackId.toString())
            remove(firstRead(trackId))
            remove(lastRead(trackId))
        }
    }

    /** Drops the queued chapter once the tracker has [lastChapterRead]; a later one is still to be sent. */
    fun removeUpTo(trackId: Long, lastChapterRead: Double) {
        if (preferences.getFloat(trackId.toString(), 0f) <= lastChapterRead.toFloat()) remove(trackId)
    }

    fun getItems(): List<DelayedTrackingItem> {
        return preferences.all.mapNotNull {
            DelayedTrackingItem(
                // The other keys are the days of reading
                trackId = it.key.toLongOrNull() ?: return@mapNotNull null,
                lastChapterRead = it.value.toString().toFloat(),
            )
        }
    }

    private fun firstRead(trackId: Long) = "${trackId}_first"

    private fun lastRead(trackId: Long) = "${trackId}_last"

    data class DelayedTrackingItem(
        val trackId: Long,
        val lastChapterRead: Float,
    )
}
