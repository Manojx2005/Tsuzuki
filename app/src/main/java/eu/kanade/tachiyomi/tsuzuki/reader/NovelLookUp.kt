package eu.kanade.tachiyomi.tsuzuki.reader

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A place in a chapter: the character at the top of the screen and how many pixels of its line are above it (text
 * view), and how far down the chapter the top of the screen is, 0 to 1 (web view, and the text view's fallback).
 */
internal data class NovelPlace(
    val chapterId: Long,
    val fraction: Float,
    val offset: Int? = null,
    val linePx: Int = 0,
)

/** Where a chapter opens after a link or after Back: a named place in it, an exact place, or its start. */
internal data class NovelLanding(val anchor: String? = null, val place: NovelPlace? = null)

/**
 * Remembers where the first link was followed from while the reader looks something up in another part of the book.
 * As long as it does, nothing is saved as reading progress and Back returns there. Reading on for two screens, or
 * moving to another chapter, makes the new place the one being read. Main thread only.
 */
internal class NovelLookUp {

    private val originFlow = MutableStateFlow<NovelPlace?>(null)
    val origin: StateFlow<NovelPlace?> = originFlow.asStateFlow()

    val isActive: Boolean get() = originFlow.value != null

    private var landedAt: Float? = null

    /** A link was followed from [place]; false when an earlier link already set the place to return to. */
    fun follow(place: NovelPlace): Boolean {
        landedAt = null
        if (isActive) return false
        originFlow.value = place
        return true
    }

    /** The link's target is on screen, [screens] screen heights (or pages) down; null when that isn't known yet. */
    fun landed(screens: Float?) {
        landedAt = screens
    }

    /** The page now sits at [screens]. True when this was reading on, which ends the look-up. */
    fun movedTo(screens: Float): Boolean {
        if (!isActive) return false
        val start = landedAt ?: screens.also { landedAt = it }
        if (screens - start < SCREENS_OF_READING_ON) return false
        end()
        return true
    }

    fun end() {
        landedAt = null
        originFlow.value = null
    }

    private companion object {
        const val SCREENS_OF_READING_ON = 2f
    }
}
