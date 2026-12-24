package eu.kanade.tachiyomi.tsuzuki.reader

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

    /**
     * Whether [percent] may be saved over [savedPercent]. [allowance] is the step back that is always fine. The choice
     * counts for one saved step back; after that the saved place is the new one.
     */
    fun maySave(chapterId: Long?, percent: Int, savedPercent: Int, allowance: Int): Boolean {
        if (percent >= savedPercent - allowance) return true
        val chosen = target ?: return false
        if (chosen.chapterId != chapterId || percent < chosen.percent - allowance) return false
        target = null
        return true
    }
}
