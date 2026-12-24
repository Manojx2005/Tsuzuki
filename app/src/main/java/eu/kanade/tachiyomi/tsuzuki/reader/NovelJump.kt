package eu.kanade.tachiyomi.tsuzuki.reader

import kotlin.math.abs

/**
 * Remembers that the reader chose to go back, with Top or the progress slider.
 *
 * Saving normally refuses a large step back, because a page that is laid out again can report 0 % by mistake. A chosen
 * step back must be saved, or the book opens at the old place the next time.
 */
internal class NovelJump {

    private data class Target(val chapterId: Long, val percent: Int)

    @Volatile
    private var target: Target? = null

    fun chose(chapterId: Long?, percent: Int) {
        target = chapterId?.let { Target(it, percent) }
    }

    /** Whether the chosen place of this chapter still has to be saved. */
    fun isPending(chapterId: Long?): Boolean = chapterId != null && target?.chapterId == chapterId

    /**
     * Whether [percent] may be saved over [savedPercent]. [allowance] is the step back that is always fine.
     *
     * The choice ends as soon as the saved or the new place is at the chosen one. If it stayed, a false 0 % much later
     * would pass for it. A save from the old place that was still waiting does not end it.
     */
    fun maySave(chapterId: Long?, percent: Int, savedPercent: Int, allowance: Int): Boolean {
        val smallStep = percent >= savedPercent - allowance
        val chosen = target?.takeIf { it.chapterId == chapterId } ?: return smallStep
        val landed = abs(percent - chosen.percent) <= allowance || abs(savedPercent - chosen.percent) <= allowance
        val chosenStep = !smallStep && percent >= chosen.percent - allowance
        if (landed || chosenStep) target = null
        return smallStep || chosenStep
    }
}
