package eu.kanade.tachiyomi.tsuzuki.reader

/**
 * Index in the loaded-chapter list that the next-chapter hand-off must start from: the chapter
 * that is actually being read aloud (matched by id, so queue trimming cannot skew it). The
 * viewport chapter is only a fallback for when nothing is playing, because during autoplay the
 * viewport can lag behind the speech and would re-select the chapter that just finished.
 */
internal fun ttsHandoffAnchorIndex(
    loadedChapterIds: List<Long?>,
    playbackChapterId: Long?,
    fallbackIndex: Int,
): Int {
    if (playbackChapterId == null) return fallbackIndex
    val index = loadedChapterIds.indexOf(playbackChapterId)
    return if (index >= 0) index else fallbackIndex
}

/** What to do with a start of the voice that waited for its chapter to load. */
internal enum class DeferredTtsStart { START, WAIT_FOR_RESUME, DROP }

/** The listener may have stopped or paused, or the sleep timer run out, while the chapter was loading. */
internal fun deferredTtsStart(sessionActive: Boolean, paused: Boolean): DeferredTtsStart = when {
    !sessionActive -> DeferredTtsStart.DROP
    paused -> DeferredTtsStart.WAIT_FOR_RESUME
    else -> DeferredTtsStart.START
}

/** Which chunk had its progress saved last, so a repeated one is not saved again. */
internal class TtsSavedChunk {
    private var last: Pair<Long?, Int>? = null

    /** True once per chunk in a row. The chapter counts too: chunk 0 of the next one is a new place. */
    fun isNew(chapterId: Long?, chunkIndex: Int): Boolean {
        val chunk = chapterId to chunkIndex
        return (chunk != last).also { last = chunk }
    }
}

/** Chapter title for the Listen dock: the playing chapter while speech is active, else the viewport's. */
internal fun listenDockChapterTitle(
    playbackChapterId: Long?,
    playbackChapterTitle: String?,
    viewportChapterTitle: String?,
): String? = if (playbackChapterId != null) playbackChapterTitle ?: viewportChapterTitle else viewportChapterTitle
